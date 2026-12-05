package id.kursusku.controller;

import id.kursusku.model.Bill;
import id.kursusku.model.Payment;
import id.kursusku.service.BillService;
import id.kursusku.util.Async;
import id.kursusku.util.DbErrors;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Tagihan dan pembayaran. Form kosong membuat tagihan bulanan; memilih baris membuka pembayarannya. */
public class BillPage extends CrudPage<Bill> {

    private final BillService service;

    private VBox createBox;
    private TextField period;
    private VBox detailBox;
    private Label info;
    private TextField amount;
    private DatePicker dueDate;
    private VBox paymentList;
    private VBox payBox;
    private TextField payAmount;
    private DatePicker payDate;
    private ComboBox<String> payMethod;

    private volatile int missing;
    private volatile int created;
    private Bill shown;

    public BillPage(BillService service) {
        this.service = service;
    }

    @Override protected String title() { return "Tagihan"; }
    @Override protected String subtitle() { return "Biaya pendaftaran, SPP bulanan, dan pembayaran"; }
    @Override protected String entityName() { return "tagihan"; }

    @Override
    protected void buildColumns() {
        column("Murid", 120, Bill::studentName);
        column("Tagihan", 95, BillPage::name);
        column("Sisa", 80, b -> Formats.money(b.remaining()));
        column("Jatuh tempo", 90, b -> Formats.date(b.dueDate()));
        column("Status", 140, b -> b.status(LocalDate.now()).label());
    }

    @Override
    protected void buildForm() {
        period = textField("Contoh: 12/2026");
        Label hint = muted("SPP dibuat untuk semua pendaftaran yang berjalan pada bulan itu, ditambah biaya "
                + "pendaftaran murid baru. Tagihan yang sudah ada tidak dibuat dua kali.");
        createBox = extra(new VBox(6, caption("Periode SPP (bb/tttt)"), period, hint));

        info = new Label();
        info.setWrapText(true);
        amount = textField("Jumlah");
        dueDate = datePicker();
        dueDate.setMaxWidth(Double.MAX_VALUE);
        paymentList = new VBox(4);
        payAmount = textField("Jumlah dibayar");
        payDate = datePicker();
        payDate.setMaxWidth(Double.MAX_VALUE);
        payMethod = new ComboBox<>();
        payMethod.getItems().setAll(BillService.METHODS);
        payMethod.setMaxWidth(Double.MAX_VALUE);
        Button pay = new Button("Catat pembayaran");
        pay.getStyleClass().add("primary");
        pay.setMaxWidth(Double.MAX_VALUE);
        pay.setOnAction(event -> pay());
        payBox = new VBox(6, caption("Jumlah dibayar (Rp)"), payAmount, caption("Tanggal bayar"), payDate,
                caption("Metode"), payMethod, pay);
        detailBox = extra(new VBox(6, info, heading("Pembayaran"), paymentList, payBox,
                heading("Ubah tagihan"), caption("Jumlah tagihan (Rp)"), amount, caption("Jatuh tempo"), dueDate));
    }

    @Override
    protected List<Bill> fetch() throws Exception {
        missing = service.missingSpp(YearMonth.now());
        return service.findAll();
    }

    @Override
    protected void applyOptions() {
        showNotices(missing == 0 ? List.of() : List.of(missing + " pendaftaran belum punya tagihan SPP "
                + Formats.month(YearMonth.now()) + ". Klik \"Buat tagihan\" untuk membuatnya."));
    }

    @Override
    protected void fill(Bill bill) {
        shown = bill;
        show(createBox, bill == null);
        show(detailBox, bill != null);
        if (bill == null) {
            period.setText(Formats.month(YearMonth.now()));
            return;
        }
        info.setText(bill.studentName() + "\n" + name(bill) + " - " + bill.courseName()
                + "\nJumlah " + Formats.money(bill.amount()) + ", dibayar " + Formats.money(bill.paid())
                + "\nSisa " + Formats.money(bill.remaining()) + " (" + bill.status(LocalDate.now()).label() + ")");
        amount.setText(Formats.moneyInput(bill.amount()));
        amount.setDisable(bill.paid().signum() > 0);
        setDate(dueDate, bill.dueDate());
        show(payBox, bill.remaining().signum() > 0);
        payAmount.setText(Formats.moneyInput(bill.remaining()));
        setDate(payDate, LocalDate.now());
        payMethod.setValue(BillService.METHODS.getFirst());
        loadPayments(bill);
    }

    @Override
    protected String saveLabel(Bill bill) {
        return bill == null ? "Buat tagihan" : "Simpan perubahan tagihan";
    }

    @Override
    protected String formTitle(Bill bill) {
        return bill == null ? "Buat tagihan bulanan" : "Rincian tagihan";
    }

    @Override
    protected String savedMessage(Bill bill) {
        if (bill != null) {
            return "Perubahan tagihan disimpan";
        }
        return created == 0 ? "Tidak ada tagihan baru; semua sudah dibuat" : created + " tagihan dibuat";
    }

    @Override
    protected Action prepareSave(Bill current) throws ValidationException {
        if (current == null) {
            YearMonth month = Formats.parseMonth(period.getText());
            return () -> created = service.generate(month, LocalDate.now());
        }
        var newAmount = Formats.parseMoney(amount.getText(), "Jumlah tagihan");
        LocalDate due = readDate(dueDate, "Jatuh tempo");
        return () -> service.update(current.id(), newAmount, due);
    }

    @Override
    protected Action prepareDelete(Bill bill) {
        return () -> service.delete(bill.id());
    }

    @Override
    protected String describe(Bill bill) {
        return "Tagihan " + name(bill) + " " + bill.studentName();
    }

    static String name(Bill bill) {
        return "spp".equals(bill.type()) ? "SPP " + Formats.month(YearMonth.from(bill.period())) : "Pendaftaran";
    }

    private void pay() {
        Bill bill = shown;
        try {
            var value = Formats.parseMoney(payAmount.getText(), "Jumlah pembayaran");
            LocalDate date = readDate(payDate, "Tanggal pembayaran");
            String method = payMethod.getValue();
            perform(() -> service.pay(bill.id(), date, value, method), () -> "Pembayaran dicatat");
        } catch (ValidationException e) {
            showError(e);
        }
    }

    private void loadPayments(Bill bill) {
        paymentList.getChildren().setAll(muted("Memuat..."));
        Async.run(() -> service.payments(bill.id()), payments -> {
            if (shown != bill) {
                return;
            }
            paymentList.getChildren().setAll(payments.stream().map(this::paymentRow).toList());
            if (payments.isEmpty()) {
                paymentList.getChildren().add(muted("Belum ada pembayaran."));
            }
        }, error -> paymentList.getChildren().setAll(muted(DbErrors.message(error))));
    }

    private Node paymentRow(Payment payment) {
        String text = Formats.date(payment.date()) + "  " + Formats.money(payment.amount()) + "  " + payment.method();
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(label, Priority.ALWAYS);
        Button remove = new Button("Hapus");
        remove.getStyleClass().add("danger");
        remove.setMinWidth(Button.USE_PREF_SIZE);
        remove.setOnAction(event -> {
            if (confirm("Hapus pembayaran?", "Pembayaran " + text.replaceAll("\\s+", " ") + " akan dihapus.")) {
                perform(() -> service.deletePayment(payment.id()), () -> "Pembayaran dihapus");
            }
        });
        HBox row = new HBox(6, label, remove);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private static Label caption(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("field-label");
        return label;
    }

    private static Label heading(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("subtitle");
        return label;
    }

    private static Label muted(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("muted");
        label.setWrapText(true);
        return label;
    }
}
