package id.kursusku.controller;

import id.kursusku.model.Grade;
import id.kursusku.service.Services;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class GradePage extends CrudPage<Grade> {

    private final Services services;
    private ComboBox<Option> enrollment;
    private TextField kind;
    private TextField score;
    private DatePicker date;
    private volatile List<Option> enrollmentOptions = List.of();

    public GradePage(Services services) {
        this.services = services;
    }

    @Override protected String title() { return "Nilai"; }
    @Override protected String subtitle() { return "Nilai kuis, ujian, dan tugas tiap murid per kelas"; }
    @Override protected String entityName() { return "nilai"; }

    @Override
    protected void buildColumns() {
        column("Tanggal", 100, g -> Formats.date(g.date()));
        column("Murid", 150, Grade::studentName);
        column("Kelas", 150, Grade::courseName);
        column("Jenis", 100, Grade::kind);
        column("Skor", 60, g -> scoreText(g.score()));
    }

    @Override
    protected void buildForm() {
        enrollment = field("Murid dan kelas", new ComboBox<>());
        enrollment.setPromptText("Pilih pendaftaran");
        kind = field("Jenis nilai", textField("Contoh: Kuis, Ujian"));
        score = field("Skor (0-100)", textField("Contoh: 85"));
        date = field("Tanggal", datePicker());
    }

    @Override
    protected List<Grade> fetch() throws Exception {
        enrollmentOptions = services.enrollments().findAll().stream()
                .map(e -> new Option(e.id(), e.studentName() + " - " + e.courseName()))
                .toList();
        return services.grades().findAll();
    }

    @Override
    protected void applyOptions() {
        setOptions(enrollment, enrollmentOptions);
    }

    @Override
    protected void fill(Grade g) {
        select(enrollment, g == null ? null : g.enrollmentId());
        kind.setText(g == null ? "" : g.kind());
        score.setText(g == null ? "" : scoreText(g.score()));
        setDate(date, g == null ? LocalDate.now() : g.date());
    }

    @Override
    protected Action prepareSave(Grade current) throws ValidationException {
        Option chosen = Validator.chosen(enrollment.getValue(), "Murid dan kelas");
        Grade input = new Grade(current == null ? null : current.id(), chosen.id(), "", "", kind.getText(),
                Formats.parseScore(score.getText()), readDate(date, "Tanggal nilai"));
        return () -> services.grades().save(input);
    }

    @Override
    protected Action prepareDelete(Grade g) {
        return () -> services.grades().delete(g.id());
    }

    @Override
    protected String describe(Grade g) {
        return "Nilai " + g.kind() + " " + g.studentName();
    }

    private static String scoreText(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
