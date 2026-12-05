package id.kursusku.controller;

import id.kursusku.model.AbsenceWarning;
import id.kursusku.model.Meeting;
import id.kursusku.model.RosterEntry;
import id.kursusku.model.Schedule;
import id.kursusku.model.Teacher;
import id.kursusku.service.MeetingService;
import id.kursusku.service.Services;
import id.kursusku.util.Animations;
import id.kursusku.util.Async;
import id.kursusku.util.DbErrors;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Pencatatan pertemuan: kehadiran guru (atau pengganti), honor, dan presensi murid. */
public class AttendancePage extends CrudPage<Meeting> {

    private static final String UNRECORDED = "-";

    private final Services services;
    private ComboBox<Option> schedule;
    private DatePicker date;
    private ComboBox<Option> teacher;
    private CheckBox teacherPresent;
    private Label honorInfo;
    private VBox rosterBox;
    private final Map<Integer, ComboBox<String>> statusBoxes = new LinkedHashMap<>();

    private volatile List<Schedule> schedules = List.of();
    private volatile List<Teacher> teachers = List.of();
    private volatile List<AbsenceWarning> warnings = List.of();

    private Meeting editing;
    private boolean filling;
    /** Pertemuan, jadwal, dan tanggal yang daftar muridnya diminta terakhir. */
    private List<Object> rosterRequest;
    private boolean rosterReady;

    public AttendancePage(Services services) {
        this.services = services;
    }

    @Override protected String title() { return "Presensi"; }
    @Override protected String subtitle() { return "Pertemuan, kehadiran guru, honor, dan presensi murid"; }
    @Override protected String entityName() { return "pertemuan"; }

    @Override
    protected void buildColumns() {
        column("Tanggal", 100, m -> Formats.date(m.date()));
        column("Kelas", 130, Meeting::courseName);
        column("Guru", 180, m -> m.teacherName()
                + (!m.teacherPresent() ? " (tidak hadir)" : m.substitute() ? " (pengganti)" : ""));
        column("Honor", 80, m -> Formats.money(m.honor()));
    }

    @Override
    protected void buildForm() {
        schedule = field("Jadwal", new ComboBox<>());
        schedule.setPromptText("Pilih jadwal");
        date = field("Tanggal pertemuan", datePicker());
        teacher = field("Guru bertugas (pilih lain jika diganti)", new ComboBox<>());
        teacher.setPromptText("Pilih guru");
        teacherPresent = extra(new CheckBox("Guru hadir"));
        honorInfo = extra(new Label());
        honorInfo.getStyleClass().add("muted");
        honorInfo.setWrapText(true);
        Label heading = extra(new Label("Presensi murid"));
        heading.getStyleClass().add("subtitle");
        rosterBox = extra(new VBox(5));

        schedule.valueProperty().addListener((observable, old, value) -> {
            if (!filling && value != null && (old == null || old.id() != value.id())) {
                suggestDefaults(value.id());
                loadRoster();
            }
        });
        date.valueProperty().addListener((observable, old, value) -> {
            if (!filling) {
                loadRoster();
            }
        });
        // Tanggal yang diketik langsung dipakai tanpa harus menekan Enter.
        date.getEditor().focusedProperty().addListener((observable, was, focused) -> {
            if (!focused) {
                try {
                    LocalDate typed = Formats.parseDate(date.getEditor().getText(), "Tanggal");
                    date.setValue(typed);
                } catch (ValidationException ignored) {
                    // Kesalahan format dilaporkan saat disimpan.
                }
            }
        });
        teacher.valueProperty().addListener((observable, old, value) -> updateHonorInfo());
        teacherPresent.selectedProperty().addListener((observable, old, value) -> {
            rosterBox.setDisable(!value);
            updateHonorInfo();
        });
    }

    @Override
    protected List<Meeting> fetch() throws Exception {
        schedules = services.schedules().findAll();
        teachers = services.teachers().findAll();
        warnings = services.meetings().absenceWarnings();
        return services.meetings().findAll();
    }

    @Override
    protected void applyOptions() {
        filling = true;
        setOptions(schedule, schedules.stream()
                .map(s -> new Option(s.id(), Formats.day(s.day()) + " " + Formats.time(s.start()) + " "
                        + s.courseName()))
                .toList());
        setOptions(teacher, teachers.stream()
                .map(t -> new Option(t.id(), t.name() + (t.active() ? "" : " (nonaktif)")))
                .toList());
        filling = false;
        showNotices(warnings.stream().map(MeetingService::describe).toList());
    }

    @Override
    protected void fill(Meeting m) {
        filling = true;
        editing = m;
        select(schedule, m == null ? null : m.scheduleId());
        // Jadwal pertemuan yang sudah dicatat tidak bisa diganti.
        schedule.setDisable(m != null);
        setDate(date, m == null ? null : m.date());
        select(teacher, m == null ? null : m.teacherId());
        teacherPresent.setSelected(m == null || m.teacherPresent());
        filling = false;
        updateHonorInfo();
        rosterRequest = null;
        loadRoster();
    }

    @Override
    protected Action prepareSave(Meeting current) throws ValidationException {
        Option chosenSchedule = Validator.chosen(schedule.getValue(), "Jadwal");
        LocalDate day = readDate(date, "Tanggal pertemuan");
        Validator.chosen(day, "Tanggal pertemuan");
        Option chosenTeacher = Validator.chosen(teacher.getValue(), "Guru");
        boolean present = teacherPresent.isSelected();
        loadRoster();
        if (present && !rosterReady) {
            throw new ValidationException("Daftar murid sedang dimuat. Periksa presensinya lalu simpan lagi.");
        }
        Map<Integer, String> attendance = new LinkedHashMap<>();
        if (present) {
            statusBoxes.forEach((studentId, box) -> {
                if (!UNRECORDED.equals(box.getValue())) {
                    attendance.put(studentId, box.getValue());
                }
            });
        }
        Integer id = current == null ? null : current.id();
        return () -> services.meetings()
                .save(id, chosenSchedule.id(), day, chosenTeacher.id(), present, attendance);
    }

    @Override
    protected Action prepareDelete(Meeting m) {
        return () -> services.meetings().delete(m.id());
    }

    @Override
    protected String describe(Meeting m) {
        return "Pertemuan " + m.courseName() + " tanggal " + Formats.date(m.date()) + " beserta presensinya";
    }

    /** Untuk pertemuan baru: guru sesuai jadwal dan tanggal terakhir yang jatuh pada hari jadwal. */
    private void suggestDefaults(int scheduleId) {
        if (editing != null) {
            return;
        }
        schedules.stream().filter(s -> s.id() == scheduleId).findFirst().ifPresent(s -> {
            filling = true;
            select(teacher, s.teacherId());
            setDate(date, LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.of(s.day()))));
            filling = false;
            updateHonorInfo();
        });
    }

    private void updateHonorInfo() {
        Option chosen = teacher.getValue();
        if (!teacherPresent.isSelected()) {
            honorInfo.setText("Pertemuan batal: honor Rp0 dan presensi tidak dicatat.");
        } else if (chosen == null) {
            honorInfo.setText("");
        } else if (editing != null && editing.teacherPresent() && editing.teacherId() == chosen.id()) {
            honorInfo.setText("Honor tercatat: " + Formats.money(editing.honor()));
        } else {
            honorInfo.setText(teachers.stream().filter(t -> t.id() == chosen.id()).findFirst()
                    .map(t -> "Honor: " + Formats.money(t.ratePerMeeting())).orElse(""));
        }
    }

    private void loadRoster() {
        Option chosen = schedule.getValue();
        LocalDate day = date.getValue();
        Integer meetingId = editing == null ? null : editing.id();
        List<Object> request = java.util.Arrays.asList(meetingId, chosen == null ? null : chosen.id(), day);
        if (Objects.equals(request, rosterRequest)) {
            return;
        }
        rosterRequest = request;
        rosterReady = false;
        statusBoxes.clear();
        if (chosen == null || day == null) {
            showRosterMessage("Pilih jadwal dan tanggal.");
            return;
        }
        showRosterMessage("Memuat murid...");
        Async.run(() -> services.meetings().roster(chosen.id(), day, meetingId), entries -> {
            if (request == rosterRequest) {
                showRoster(entries, meetingId == null);
            }
        }, error -> {
            if (request == rosterRequest) {
                rosterRequest = null;
                showRosterMessage(DbErrors.message(error));
            }
        });
    }

    private void showRoster(List<RosterEntry> entries, boolean newMeeting) {
        rosterBox.getChildren().clear();
        for (RosterEntry entry : entries) {
            ComboBox<String> status = new ComboBox<>();
            status.getItems().add(UNRECORDED);
            status.getItems().addAll(MeetingService.STATUSES);
            String initial = newMeeting ? "hadir" : UNRECORDED;
            status.setValue(entry.status() == null ? initial : entry.status());
            status.setPrefWidth(100);
            status.setMinWidth(100);
            Label name = new Label(entry.studentName());
            name.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(name, Priority.ALWAYS);
            HBox row = new HBox(8, name, status);
            row.setAlignment(Pos.CENTER_LEFT);
            statusBoxes.put(entry.studentId(), status);
            rosterBox.getChildren().add(row);
        }
        rosterReady = true;
        if (entries.isEmpty()) {
            showRosterMessage("Tidak ada murid terdaftar pada tanggal ini.");
        } else {
            Animations.stagger(rosterBox.getChildren());
        }
    }

    private void showRosterMessage(String text) {
        Label message = new Label(text);
        message.getStyleClass().add("muted");
        message.setWrapText(true);
        rosterBox.getChildren().setAll(message);
    }
}
