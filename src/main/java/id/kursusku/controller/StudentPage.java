package id.kursusku.controller;

import id.kursusku.model.BillStatus;
import id.kursusku.model.Student;
import id.kursusku.service.Services;
import id.kursusku.service.StudentService;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class StudentPage extends CrudPage<Student> {

    private final StudentService service;
    private TextField name;
    private TextField contact;
    private DatePicker registeredOn;
    private CheckBox active;

    private final Services services;
    private volatile Map<Integer, BillStatus> sppStatus = Map.of();

    public StudentPage(Services services) {
        this.services = services;
        this.service = services.students();
    }

    @Override protected String title() { return "Murid"; }
    @Override protected String subtitle() { return "Daftar murid lembaga kursus"; }
    @Override protected String entityName() { return "murid"; }

    @Override
    protected void buildColumns() {
        column("Nama", 130, Student::name);
        column("Kontak", 115, s -> s.contact() == null ? "-" : s.contact());
        column("Tanggal daftar", 110, s -> Formats.date(s.registeredOn()));
        column("Status", 65, s -> s.active() ? "Aktif" : "Nonaktif");
        column("Status SPP", 140, s -> sppStatus.containsKey(s.id()) ? sppStatus.get(s.id()).label() : "-");
    }

    @Override
    protected void buildForm() {
        name = field("Nama", textField("Nama lengkap"));
        contact = field("Kontak (boleh kosong)", textField("Nomor HP atau email"));
        registeredOn = field("Tanggal daftar", datePicker());
        active = extra(new CheckBox("Murid aktif"));
    }

    @Override
    protected List<Student> fetch() throws Exception {
        sppStatus = services.bills().sppStatus(LocalDate.now());
        return service.findAll();
    }

    @Override
    protected void fill(Student s) {
        name.setText(s == null ? "" : s.name());
        contact.setText(s == null || s.contact() == null ? "" : s.contact());
        setDate(registeredOn, s == null ? LocalDate.now() : s.registeredOn());
        active.setSelected(s == null || s.active());
    }

    @Override
    protected Action prepareSave(Student current) throws ValidationException {
        Student input = new Student(current == null ? null : current.id(), name.getText(), contact.getText(),
                readDate(registeredOn, "Tanggal daftar"), active.isSelected());
        return () -> service.save(input);
    }

    @Override
    protected Action prepareDelete(Student s) {
        return () -> service.delete(s.id());
    }

    @Override
    protected String describe(Student s) {
        return "Murid " + s.name();
    }
}
