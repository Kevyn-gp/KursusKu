package id.kursusku.controller;

import id.kursusku.model.Expense;
import id.kursusku.model.HonorBalance;
import id.kursusku.service.ExpenseService;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import java.time.LocalDate;
import java.util.List;

/** Pengeluaran lembaga, termasuk pembayaran honor guru. */
public class ExpensePage extends CrudPage<Expense> {

    private final ExpenseService service;
    private ComboBox<String> category;
    private ComboBox<Option> teacher;
    private Label honorInfo;
    private TextField amount;
    private DatePicker date;
    private TextField note;
    private volatile List<HonorBalance> balances = List.of();

    public ExpensePage(ExpenseService service) {
        this.service = service;
    }

    @Override protected String title() { return "Pengeluaran"; }
    @Override protected String subtitle() { return "Biaya operasional dan pembayaran honor guru"; }
    @Override protected String entityName() { return "pengeluaran"; }

    @Override
    protected void buildColumns() {
        column("Tanggal", 95, e -> Formats.date(e.date()));
        column("Kategori", 100, Expense::category);
        column("Jumlah", 90, e -> Formats.money(e.amount()));
        column("Guru", 100, e -> e.teacherName() == null ? "-" : e.teacherName());
        column("Keterangan", 140, e -> e.note() == null ? "-" : e.note());
    }

    @Override
    protected void buildForm() {
        category = field("Kategori (boleh diketik sendiri)", new ComboBox<>());
        category.setEditable(true);
        category.getItems().setAll(ExpenseService.CATEGORIES);
        teacher = field("Guru penerima honor", new ComboBox<>());
        teacher.setPromptText("Pilih guru");
        honorInfo = extra(new Label());
        honorInfo.getStyleClass().add("muted");
        honorInfo.setWrapText(true);
        amount = field("Jumlah (Rp)", textField("Contoh: 350.000"));
        date = field("Tanggal", datePicker());
        note = field("Keterangan (boleh kosong)", textField("Contoh: Honor November"));

        category.getEditor().textProperty().addListener((observable, old, text) -> updateHonor());
        teacher.valueProperty().addListener((observable, old, value) -> updateHonor());
    }

    @Override
    protected List<Expense> fetch() throws Exception {
        balances = service.honorBalances();
        return service.findAll();
    }

    @Override
    protected void applyOptions() {
        setOptions(teacher, balances.stream().map(b -> new Option(b.teacherId(), b.teacherName())).toList());
        updateHonor();
        showNotices(balances.stream()
                .filter(b -> b.remaining().signum() != 0)
                .map(ExpenseService::describe)
                .toList());
    }

    @Override
    protected void fill(Expense e) {
        category.setValue(e == null ? "Lainnya" : e.category());
        category.getEditor().setText(category.getValue());
        select(teacher, e == null ? null : e.teacherId());
        amount.setText(e == null ? "" : Formats.moneyInput(e.amount()));
        setDate(date, e == null ? LocalDate.now() : e.date());
        note.setText(e == null || e.note() == null ? "" : e.note());
        updateHonor();
    }

    @Override
    protected Action prepareSave(Expense current) throws ValidationException {
        String chosen = category.getEditor().getText();
        Integer teacherId = null;
        if (isHonor()) {
            teacherId = Validator.chosen(teacher.getValue(), "Guru penerima honor").id();
        }
        Expense input = new Expense(current == null ? null : current.id(), chosen, readDate(date, "Tanggal"),
                Formats.parseMoney(amount.getText(), "Jumlah"), note.getText(), teacherId, null);
        return () -> service.save(input);
    }

    @Override
    protected Action prepareDelete(Expense e) {
        return () -> service.delete(e.id());
    }

    @Override
    protected String describe(Expense e) {
        return "Pengeluaran " + e.category() + " " + Formats.money(e.amount());
    }

    private boolean isHonor() {
        String text = category.getEditor().getText();
        return text != null && ExpenseService.HONOR.equalsIgnoreCase(text.strip());
    }

    private void updateHonor() {
        if (teacher == null || honorInfo == null) {
            return;
        }
        boolean honor = isHonor();
        teacher.setDisable(!honor);
        Option chosen = teacher.getValue();
        honorInfo.setText(!honor || chosen == null ? "" : balances.stream()
                .filter(b -> b.teacherId() == chosen.id()).findFirst()
                .map(b -> "Honor dari pertemuan " + Formats.money(b.accrued()) + ", sudah dibayar "
                        + Formats.money(b.paid()) + ", sisa " + Formats.money(b.remaining()))
                .orElse(""));
    }
}
