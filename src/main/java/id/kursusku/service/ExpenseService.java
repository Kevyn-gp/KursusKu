package id.kursusku.service;

import id.kursusku.dao.ExpenseDao;
import id.kursusku.model.Expense;
import id.kursusku.model.HonorBalance;
import id.kursusku.model.MonthlyReport;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Pengeluaran (termasuk pembayaran honor) dan laporan bulanan. */
public class ExpenseService {

    public static final String HONOR = "Honor guru";
    public static final List<String> CATEGORIES = List.of(HONOR, "Listrik", "Sewa", "Perlengkapan", "Lainnya");

    private final ExpenseDao dao;

    public ExpenseService(ExpenseDao dao) {
        this.dao = dao;
    }

    public List<Expense> findAll() throws SQLException {
        return dao.findAll();
    }

    public List<HonorBalance> honorBalances() throws SQLException {
        return dao.honorBalances(HONOR, 0);
    }

    /** Sisa honor negatif terjadi jika pertemuan dihapus atau diubah setelah honornya dibayar. */
    public static String describe(HonorBalance b) {
        return b.remaining().signum() > 0
                ? "Honor " + b.teacherName() + " belum dibayar: " + Formats.money(b.remaining())
                : "Honor " + b.teacherName() + " lebih bayar " + Formats.money(b.remaining().negate())
                        + " (pertemuan dihapus atau diubah setelah dibayar)";
    }

    public void save(Expense input) throws SQLException, ValidationException {
        String category = Validator.required(input.category(), "Kategori", 50);
        // Samakan penulisan agar "honor guru" tidak menjadi kategori terpisah.
        category = CATEGORIES.stream().filter(category::equalsIgnoreCase).findFirst().orElse(category);
        Validator.chosen(input.date(), "Tanggal");
        Validator.chosen(input.amount(), "Jumlah");
        if (input.amount().signum() <= 0) {
            throw new ValidationException("Jumlah harus lebih dari 0.");
        }
        if (input.date().isAfter(LocalDate.now())) {
            throw new ValidationException("Tanggal pengeluaran tidak boleh di masa depan.");
        }
        String note = input.note() == null || input.note().isBlank() ? null : input.note().strip();
        Integer teacherId = null;
        if (HONOR.equals(category)) {
            teacherId = Validator.chosen(input.teacherId(), "Guru penerima honor");
            int wanted = teacherId;
            HonorBalance balance = dao.honorBalances(HONOR, input.id() == null ? 0 : input.id()).stream()
                    .filter(b -> b.teacherId() == wanted).findFirst()
                    .orElseThrow(() -> new ValidationException("Guru tidak ditemukan."));
            if (input.amount().compareTo(balance.remaining()) > 0) {
                throw new ValidationException(balance.remaining().signum() <= 0
                        ? "Tidak ada honor " + balance.teacherName() + " yang belum dibayar."
                        : "Pembayaran melebihi sisa honor " + balance.teacherName() + " ("
                                + Formats.money(balance.remaining()) + ").");
            }
        }
        Expense expense = new Expense(input.id(), category, input.date(), input.amount(), note, teacherId, null);
        if (expense.id() == null) {
            dao.insert(expense);
        } else {
            dao.update(expense);
        }
    }

    public void delete(int id) throws SQLException {
        dao.delete(id);
    }

    public MonthlyReport report(YearMonth month) throws SQLException {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();
        return new MonthlyReport(month, dao.revenue("pendaftaran", from, to), dao.revenue("spp", from, to),
                dao.expensesByCategory(from, to));
    }
}
