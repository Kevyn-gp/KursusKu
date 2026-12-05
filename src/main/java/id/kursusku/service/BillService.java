package id.kursusku.service;

import id.kursusku.dao.BillDao;
import id.kursusku.model.Arrears;
import id.kursusku.model.Bill;
import id.kursusku.model.BillStatus;
import id.kursusku.model.Payment;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class BillService {

    public static final BigDecimal REGISTRATION_FEE = new BigDecimal("50000");
    public static final List<String> METHODS = List.of("tunai", "transfer", "lainnya");
    private static final int DUE_DAY = 10;
    private static final int LATE_START_GRACE_DAYS = 7;
    private static final int SEVERE_MONTHS = 2;

    private final BillDao dao;

    public BillService(BillDao dao) {
        this.dao = dao;
    }

    public List<Bill> findAll() throws SQLException {
        return dao.findAll();
    }

    /**
     * Membuat SPP satu bulan untuk semua pendaftaran yang berjalan, plus biaya pendaftaran murid baru bulan itu.
     * Aman dijalankan berulang: tagihan yang sudah ada tidak dibuat lagi. Paling jauh bulan depan.
     *
     * @return jumlah tagihan baru
     */
    public int generate(YearMonth month, LocalDate today) throws SQLException, ValidationException {
        Validator.chosen(month, "Periode");
        if (month.isAfter(YearMonth.from(today).plusMonths(1))) {
            throw new ValidationException("Tagihan hanya bisa dibuat sampai bulan depan.");
        }
        LocalDate first = month.atDay(1);
        LocalDate last = month.atEndOfMonth();
        List<BillDao.NewBill> bills = new ArrayList<>();
        for (BillDao.Billable e : dao.firstEnrollmentsWithoutFee(first, last)) {
            bills.add(new BillDao.NewBill(e.studentId(), e.enrollmentId(), "pendaftaran", null,
                    REGISTRATION_FEE, e.startDate()));
        }
        for (BillDao.Billable e : dao.billable(first, last)) {
            bills.add(new BillDao.NewBill(e.studentId(), e.enrollmentId(), "spp", first, e.monthlyFee(),
                    dueDate(month, e.startDate())));
        }
        return dao.insertMissing(bills);
    }

    public int missingSpp(YearMonth month) throws SQLException {
        return dao.missingSpp(month.atDay(1), month.atEndOfMonth());
    }

    /** Tanggal 10; murid yang mulai setelah tanggal 10 bulan itu mendapat 7 hari sejak mulai. */
    static LocalDate dueDate(YearMonth month, LocalDate startDate) {
        LocalDate regular = month.atDay(DUE_DAY);
        return startDate.isAfter(regular) ? startDate.plusDays(LATE_START_GRACE_DAYS) : regular;
    }

    /** Jumlah hanya bisa diubah selama belum ada pembayaran; jatuh tempo selalu bisa. */
    public void update(int id, BigDecimal amount, LocalDate dueDate) throws SQLException, ValidationException {
        Validator.chosen(amount, "Jumlah tagihan");
        Validator.chosen(dueDate, "Jatuh tempo");
        if (amount.signum() <= 0) {
            throw new ValidationException("Jumlah tagihan harus lebih dari 0.");
        }
        Bill old = require(id);
        if (old.paid().signum() > 0 && old.amount().compareTo(amount) != 0) {
            throw new ValidationException("Tagihan ini sudah ada pembayarannya, jadi jumlahnya tidak bisa diubah.");
        }
        dao.update(id, amount, dueDate);
    }

    public void delete(int id) throws SQLException, ValidationException {
        if (require(id).paid().signum() > 0) {
            throw new ValidationException("Tagihan yang sudah ada pembayarannya tidak bisa dihapus. "
                    + "Hapus pembayarannya dulu jika salah catat.");
        }
        dao.delete(id);
    }

    public List<Payment> payments(int billId) throws SQLException {
        return dao.payments(billId);
    }

    public void pay(int billId, LocalDate date, BigDecimal amount, String method)
            throws SQLException, ValidationException {
        Validator.chosen(date, "Tanggal pembayaran");
        Validator.chosen(amount, "Jumlah pembayaran");
        Validator.chosen(method, "Metode");
        if (amount.signum() <= 0) {
            throw new ValidationException("Jumlah pembayaran harus lebih dari 0.");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new ValidationException("Tanggal pembayaran tidak boleh di masa depan.");
        }
        if (!METHODS.contains(method)) {
            throw new ValidationException("Metode harus " + String.join(", ", METHODS) + ".");
        }
        dao.addPayment(new Payment(null, billId, date, amount, method));
    }

    public void deletePayment(int paymentId) throws SQLException {
        dao.deletePayment(paymentId);
    }

    public List<Arrears> arrears(LocalDate today) throws SQLException {
        return findArrears(dao.findAll(), today);
    }

    /** Status SPP per id murid. Murid tanpa tagihan SPP tidak ada di map. */
    public Map<Integer, BillStatus> sppStatus(LocalDate today) throws SQLException {
        return sppStatus(dao.findAll(), today);
    }

    /** Menunggak mengalahkan belum jatuh tempo, yang mengalahkan lunas. */
    static Map<Integer, BillStatus> sppStatus(List<Bill> bills, LocalDate today) {
        return bills.stream().filter(b -> "spp".equals(b.type())).collect(Collectors.toMap(
                Bill::studentId, b -> b.status(today),
                (a, b) -> a.compareTo(b) >= 0 ? a : b));
    }

    /** Tunggakan semua tagihan (SPP dan pendaftaran) yang lewat jatuh tempo, yang terlama lebih dulu. */
    static List<Arrears> findArrears(List<Bill> bills, LocalDate today) {
        Map<Integer, List<Bill>> overdue = bills.stream()
                .filter(b -> b.status(today) == BillStatus.OVERDUE)
                .collect(Collectors.groupingBy(Bill::studentId, LinkedHashMap::new, Collectors.toList()));
        return overdue.values().stream().map(list -> {
            LocalDate oldest = list.stream().map(Bill::dueDate).min(Comparator.naturalOrder()).orElseThrow();
            BigDecimal total = list.stream().map(Bill::remaining).reduce(BigDecimal.ZERO, BigDecimal::add);
            Bill any = list.getFirst();
            return new Arrears(any.studentId(), any.studentName(), any.studentContact(), list.size(), total,
                    oldest, oldest.isBefore(today.minusMonths(SEVERE_MONTHS)));
        }).sorted(Comparator.comparing(Arrears::oldestDue).thenComparing(Arrears::studentName)).toList();
    }

    public static String describe(Arrears a) {
        return (a.severe() ? "PERINGATAN KERAS: " : "") + a.studentName() + " menunggak "
                + Formats.money(a.total()) + " (" + a.billCount() + " tagihan, jatuh tempo terlama "
                + Formats.date(a.oldestDue()) + ")";
    }

    private Bill require(int id) throws SQLException, ValidationException {
        return dao.findById(id).stream().findFirst()
                .orElseThrow(() -> new ValidationException("Tagihan ini sudah dihapus."));
    }
}
