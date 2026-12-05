package id.kursusku.controller;

import id.kursusku.model.Enrollment;
import id.kursusku.service.Services;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;

import java.time.LocalDate;
import java.util.List;

public class EnrollmentPage extends CrudPage<Enrollment> {

    private final Services services;
    private ComboBox<Option> student;
    private ComboBox<Option> course;
    private DatePicker startDate;
    private DatePicker endDate;
    private volatile List<Option> studentOptions = List.of();
    private volatile List<Option> courseOptions = List.of();

    public EnrollmentPage(Services services) {
        this.services = services;
    }

    @Override protected String title() { return "Pendaftaran"; }
    @Override protected String subtitle() { return "Murid yang mengikuti kelas"; }
    @Override protected String entityName() { return "pendaftaran"; }

    @Override
    protected void buildColumns() {
        column("Murid", 160, Enrollment::studentName);
        column("Kelas", 160, Enrollment::courseName);
        column("Mulai", 100, e -> Formats.date(e.startDate()));
        column("Selesai", 100, e -> e.endDate() == null ? "-" : Formats.date(e.endDate()));
    }

    @Override
    protected void buildForm() {
        student = field("Murid", new ComboBox<>());
        student.setPromptText("Pilih murid");
        course = field("Kelas", new ComboBox<>());
        course.setPromptText("Pilih kelas");
        startDate = field("Tanggal mulai", datePicker());
        endDate = field("Tanggal selesai (boleh kosong)", datePicker());
    }

    @Override
    protected List<Enrollment> fetch() throws Exception {
        studentOptions = services.students().findAll().stream()
                .map(s -> new Option(s.id(), s.name() + (s.active() ? "" : " (nonaktif)")))
                .toList();
        courseOptions = services.courses().findAll().stream()
                .map(c -> new Option(c.id(), c.name()))
                .toList();
        return services.enrollments().findAll();
    }

    @Override
    protected void applyOptions() {
        setOptions(student, studentOptions);
        setOptions(course, courseOptions);
    }

    @Override
    protected void fill(Enrollment e) {
        select(student, e == null ? null : e.studentId());
        select(course, e == null ? null : e.courseId());
        setDate(startDate, e == null ? LocalDate.now() : e.startDate());
        setDate(endDate, e == null ? null : e.endDate());
    }

    @Override
    protected Action prepareSave(Enrollment current) throws ValidationException {
        Option chosenStudent = Validator.chosen(student.getValue(), "Murid");
        Option chosenCourse = Validator.chosen(course.getValue(), "Kelas");
        Enrollment input = new Enrollment(current == null ? null : current.id(),
                chosenStudent.id(), chosenStudent.label(), chosenCourse.id(), chosenCourse.label(),
                readDate(startDate, "Tanggal mulai"), readDate(endDate, "Tanggal selesai"));
        return () -> services.enrollments().save(input);
    }

    @Override
    protected Action prepareDelete(Enrollment e) {
        return () -> services.enrollments().delete(e.id());
    }

    @Override
    protected String describe(Enrollment e) {
        return "Pendaftaran " + e.studentName() + " di kelas " + e.courseName();
    }
}
