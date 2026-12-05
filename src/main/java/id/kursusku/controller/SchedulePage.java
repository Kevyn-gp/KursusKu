package id.kursusku.controller;

import id.kursusku.model.Schedule;
import id.kursusku.service.Services;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;

import java.util.List;
import java.util.stream.IntStream;

public class SchedulePage extends CrudPage<Schedule> {

    private final Services services;
    private ComboBox<Option> course;
    private ComboBox<Option> teacher;
    private ComboBox<Option> room;
    private ComboBox<Option> day;
    private TextField start;
    private TextField end;
    private volatile List<Option> courseOptions = List.of();
    private volatile List<Option> teacherOptions = List.of();
    private volatile List<Option> roomOptions = List.of();

    public SchedulePage(Services services) {
        this.services = services;
    }

    @Override protected String title() { return "Jadwal"; }
    @Override protected String subtitle() { return "Jadwal mingguan; bentrok guru, ruang, atau kelas ditolak"; }
    @Override protected String entityName() { return "jadwal"; }

    @Override
    protected void buildColumns() {
        column("Hari", 70, s -> Formats.day(s.day()));
        column("Jam", 100, s -> Formats.time(s.start()) + "-" + Formats.time(s.end()));
        column("Kelas", 150, Schedule::courseName);
        column("Guru", 130, Schedule::teacherName);
        column("Ruang", 80, Schedule::roomName);
    }

    @Override
    protected void buildForm() {
        course = field("Kelas", new ComboBox<>());
        course.setPromptText("Pilih kelas");
        teacher = field("Guru", new ComboBox<>());
        teacher.setPromptText("Pilih guru");
        room = field("Ruang", new ComboBox<>());
        room.setPromptText("Pilih ruang");
        day = field("Hari", new ComboBox<>());
        day.getItems().setAll(IntStream.rangeClosed(1, 7)
                .mapToObj(n -> new Option(n, Formats.day(n))).toList());
        start = field("Jam mulai", textField("Contoh: 14.00"));
        end = field("Jam selesai", textField("Contoh: 15.30"));
    }

    @Override
    protected List<Schedule> fetch() throws Exception {
        courseOptions = services.courses().findAll().stream()
                .map(c -> new Option(c.id(), c.name())).toList();
        teacherOptions = services.teachers().findAll().stream()
                .map(t -> new Option(t.id(), t.name() + (t.active() ? "" : " (nonaktif)"))).toList();
        roomOptions = services.rooms().findAll().stream()
                .map(r -> new Option(r.id(), r.name())).toList();
        return services.schedules().findAll();
    }

    @Override
    protected void applyOptions() {
        setOptions(course, courseOptions);
        setOptions(teacher, teacherOptions);
        setOptions(room, roomOptions);
    }

    @Override
    protected void fill(Schedule s) {
        select(course, s == null ? null : s.courseId());
        select(teacher, s == null ? null : s.teacherId());
        select(room, s == null ? null : s.roomId());
        select(day, s == null ? 1 : s.day());
        start.setText(s == null ? "" : Formats.time(s.start()));
        end.setText(s == null ? "" : Formats.time(s.end()));
    }

    @Override
    protected Action prepareSave(Schedule current) throws ValidationException {
        Option c = Validator.chosen(course.getValue(), "Kelas");
        Option t = Validator.chosen(teacher.getValue(), "Guru");
        Option r = Validator.chosen(room.getValue(), "Ruang");
        Option d = Validator.chosen(day.getValue(), "Hari");
        Schedule input = new Schedule(current == null ? null : current.id(),
                c.id(), c.label(), t.id(), t.label(), r.id(), r.label(), d.id(),
                Formats.parseTime(start.getText(), "Jam mulai"), Formats.parseTime(end.getText(), "Jam selesai"));
        return () -> services.schedules().save(input);
    }

    @Override
    protected Action prepareDelete(Schedule s) {
        return () -> services.schedules().delete(s.id());
    }

    @Override
    protected String describe(Schedule s) {
        return "Jadwal " + s.courseName() + " hari " + Formats.day(s.day()) + " pukul " + Formats.time(s.start());
    }
}
