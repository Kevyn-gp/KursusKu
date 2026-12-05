package id.kursusku.controller;

import id.kursusku.model.Teacher;
import id.kursusku.service.TeacherService;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TextField;

import java.util.List;

public class TeacherPage extends CrudPage<Teacher> {

    private final TeacherService service;
    private TextField name;
    private TextField contact;
    private TextField rate;
    private CheckBox active;

    public TeacherPage(TeacherService service) {
        this.service = service;
    }

    @Override protected String title() { return "Guru"; }
    @Override protected String subtitle() { return "Data guru dan tarif per pertemuan"; }
    @Override protected String entityName() { return "guru"; }

    @Override
    protected void buildColumns() {
        column("Nama", 180, Teacher::name);
        column("Kontak", 140, t -> t.contact() == null ? "-" : t.contact());
        column("Tarif/pertemuan", 120, t -> Formats.money(t.ratePerMeeting()));
        column("Status", 80, t -> t.active() ? "Aktif" : "Nonaktif");
    }

    @Override
    protected void buildForm() {
        name = field("Nama", textField("Nama lengkap"));
        contact = field("Kontak (boleh kosong)", textField("Nomor HP atau email"));
        rate = field("Tarif per pertemuan (Rp)", textField("Contoh: 75.000"));
        active = extra(new CheckBox("Guru aktif"));
    }

    @Override
    protected List<Teacher> fetch() throws Exception {
        return service.findAll();
    }

    @Override
    protected void fill(Teacher t) {
        name.setText(t == null ? "" : t.name());
        contact.setText(t == null || t.contact() == null ? "" : t.contact());
        rate.setText(t == null ? "" : Formats.moneyInput(t.ratePerMeeting()));
        active.setSelected(t == null || t.active());
    }

    @Override
    protected Action prepareSave(Teacher current) throws ValidationException {
        Teacher input = new Teacher(current == null ? null : current.id(), name.getText(), contact.getText(),
                Formats.parseMoney(rate.getText(), "Tarif per pertemuan"), active.isSelected());
        return () -> service.save(input);
    }

    @Override
    protected Action prepareDelete(Teacher t) {
        return () -> service.delete(t.id());
    }

    @Override
    protected String describe(Teacher t) {
        return "Guru " + t.name();
    }
}
