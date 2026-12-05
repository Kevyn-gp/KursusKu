package id.kursusku.controller;

import id.kursusku.model.Course;
import id.kursusku.service.CourseService;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;

import java.util.List;

public class CoursePage extends CrudPage<Course> {

    private final CourseService service;
    private TextField name;
    private ComboBox<String> type;
    private TextField fee;

    public CoursePage(CourseService service) {
        this.service = service;
    }

    @Override protected String title() { return "Kelas"; }
    @Override protected String subtitle() { return "Kelas reguler, intensif, dan privat beserta SPP-nya"; }
    @Override protected String entityName() { return "kelas"; }

    @Override
    protected void buildColumns() {
        column("Nama kelas", 220, Course::name);
        column("Tipe", 100, Course::type);
        column("SPP per bulan", 130, c -> Formats.money(c.monthlyFee()));
    }

    @Override
    protected void buildForm() {
        name = field("Nama kelas", textField("Contoh: Matematika SMP"));
        type = field("Tipe", new ComboBox<>());
        type.getItems().setAll(CourseService.TYPES);
        fee = field("SPP per bulan (Rp)", textField("Contoh: 150.000"));
    }

    @Override
    protected List<Course> fetch() throws Exception {
        return service.findAll();
    }

    @Override
    protected void fill(Course c) {
        name.setText(c == null ? "" : c.name());
        type.setValue(c == null ? "reguler" : c.type());
        fee.setText(c == null ? "" : Formats.moneyInput(c.monthlyFee()));
    }

    @Override
    protected Action prepareSave(Course current) throws ValidationException {
        Course input = new Course(current == null ? null : current.id(), name.getText(), type.getValue(),
                Formats.parseMoney(fee.getText(), "SPP per bulan"));
        return () -> service.save(input);
    }

    @Override
    protected Action prepareDelete(Course c) {
        return () -> service.delete(c.id());
    }

    @Override
    protected String describe(Course c) {
        return "Kelas " + c.name();
    }
}
