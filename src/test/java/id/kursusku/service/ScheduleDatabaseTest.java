package id.kursusku.service;

import id.kursusku.dao.ScheduleDao;
import id.kursusku.model.Course;
import id.kursusku.model.Enrollment;
import id.kursusku.model.Room;
import id.kursusku.model.Schedule;
import id.kursusku.model.Student;
import id.kursusku.model.Teacher;
import id.kursusku.util.Database;
import id.kursusku.util.DbErrors;
import id.kursusku.util.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Jadwal dan data dasar terhadap PostgreSQL (lihat {@link TestDatabase}). */
class ScheduleDatabaseTest {

    // Data contoh: jadwal 1 = kelas 1, guru 1, ruang 1, Senin 14.00-15.30
    //              jadwal 2 = kelas 2, guru 2, ruang 1, Senin 15.30-17.00
    private static final int MONDAY = 1;

    @TempDir
    Path temp;

    private Services services;
    private Database database;

    @BeforeEach
    void resetDatabase() throws IOException, SQLException {
        database = TestDatabase.reset(temp);
        services = Services.create(database);
    }

    private static Schedule schedule(Integer id, int course, int teacher, int room, int day,
                                     String start, String end) {
        return new Schedule(id, course, "", teacher, "", room, "", day,
                LocalTime.parse(start), LocalTime.parse(end));
    }

    private String rejected(Schedule s) {
        return assertThrows(ValidationException.class, () -> services.schedules().save(s)).getMessage();
    }

    @Test
    void teacherClashIsRejectedWithClearMessage() {
        String message = rejected(schedule(null, 3, 1, 2, MONDAY, "14:30", "15:00"));

        assertEquals("Jadwal bentrok pada hari Senin:\n"
                + "• Guru Budi Santoso sudah mengajar Matematika SMP pukul 14.00-15.30.", message);
    }

    @Test
    void roomAndClassClashesAreRejected() {
        assertTrue(rejected(schedule(null, 3, 3, 1, MONDAY, "14:30", "15:00"))
                .contains("Ruang A sudah dipakai kelas Matematika SMP"));
        assertTrue(rejected(schedule(null, 1, 3, 2, MONDAY, "14:30", "15:00"))
                .contains("Kelas Matematika SMP sudah punya jadwal"));
    }

    @Test
    void everyKindOfOverlapIsRejected() {
        String[][] ranges = {
                {"14:00", "15:30"},   // sama persis
                {"13:00", "14:01"},   // menimpa awal satu menit
                {"15:29", "16:00"},   // menimpa akhir
                {"14:15", "15:00"},   // di dalam
                {"13:00", "18:00"}};  // melingkupi
        for (String[] range : ranges) {
            rejected(schedule(null, 3, 1, 2, MONDAY, range[0], range[1]));
        }
    }

    @Test
    void backToBackSchedulesAreAccepted() throws Exception {
        // Tepat sebelum 14.00 dan tepat setelah 17.00, dengan guru, ruang, dan kelas yang sama.
        assertDoesNotThrow(() -> services.schedules().save(schedule(null, 1, 1, 1, MONDAY, "12:30", "14:00")));
        assertDoesNotThrow(() -> services.schedules().save(schedule(null, 1, 1, 1, MONDAY, "17:00", "18:00")));
        assertEquals(5, services.schedules().findAll().size());
    }

    @Test
    void sameTimeOnAnotherDayOrWithOtherResourcesIsAccepted() {
        assertDoesNotThrow(() -> services.schedules().save(schedule(null, 1, 1, 1, 2, "14:00", "15:30")));
        assertDoesNotThrow(() -> services.schedules().save(schedule(null, 3, 3, 2, MONDAY, "14:00", "15:30")));
    }

    @Test
    void editingDoesNotClashWithItselfButStillClashesWithOthers() {
        assertDoesNotThrow(() -> services.schedules().save(schedule(1, 1, 1, 1, MONDAY, "14:15", "15:30")));
        assertTrue(rejected(schedule(1, 1, 1, 1, MONDAY, "14:15", "15:45")).contains("Bahasa Inggris"));
    }

    @Test
    void endMustBeAfterStart() {
        assertEquals("Jam selesai harus lebih besar dari jam mulai.",
                rejected(schedule(null, 3, 3, 2, 3, "15:00", "15:00")));
        rejected(schedule(null, 3, 3, 2, 3, "15:00", "14:00"));
    }

    @Test
    void databaseConstraintIsStillTranslatedWhenPrecheckIsBypassed() {
        SQLException error = assertThrows(SQLException.class,
                () -> new ScheduleDao(database).insert(schedule(null, 3, 1, 2, MONDAY, "14:30", "15:00")));

        assertEquals("Jadwal bentrok: guru ini sudah mengajar pada jam tersebut.", DbErrors.message(error));
    }

    @Test
    void scheduleRulesForInactiveTeacherAndRecordedMeetings() throws Exception {
        services.teachers().save(new Teacher(null, "Rina", null, java.math.BigDecimal.TEN, false));
        assertTrue(rejected(schedule(null, 3, 4, 2, 3, "10:00", "11:00")).contains("nonaktif"));
        assertTrue(rejected(schedule(1, 3, 1, 1, MONDAY, "14:00", "15:30")).contains("catatan pertemuan"));
    }

    @Test
    void masterDataCrudAndFriendlyDatabaseErrors() throws Exception {
        services.students().save(new Student(null, "  Fajar ", "", LocalDate.of(2026, 12, 1), true));
        Student fajar = services.students().findAll().stream()
                .filter(s -> s.name().equals("Fajar")).findFirst().orElseThrow();
        services.students().delete(fajar.id());
        assertEquals(5, services.students().findAll().size());

        services.rooms().save(new Room(null, "Ruang D"));
        services.courses().save(new Course(null, "Fisika", "reguler", new java.math.BigDecimal("175000")));
        assertEquals("Nama ruang sudah dipakai.", DbErrors.message(
                assertThrows(SQLException.class, () -> services.rooms().save(new Room(null, "Ruang A")))));
        assertTrue(DbErrors.message(assertThrows(SQLException.class, () -> services.teachers().delete(1)))
                .contains("masih dipakai"));
    }

    @Test
    void enrollmentRules() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 1);
        assertDoesNotThrow(() -> services.enrollments().save(new Enrollment(null, 3, "", 1, "", date, null)));
        assertTrue(DbErrors.message(assertThrows(SQLException.class,
                        () -> services.enrollments().save(new Enrollment(null, 1, "", 1, "", date, null))))
                .contains("sudah terdaftar"));
        assertThrows(ValidationException.class, () -> services.enrollments()
                .save(new Enrollment(null, 3, "", 3, "", date, date.minusDays(1))));

        // Pendaftaran 1 sudah punya nilai: kelasnya tidak boleh diganti, tetapi boleh diakhiri.
        assertThrows(ValidationException.class, () -> services.enrollments()
                .save(new Enrollment(1, 1, "", 2, "", LocalDate.of(2026, 9, 1), null)));
        assertDoesNotThrow(() -> services.enrollments()
                .save(new Enrollment(1, 1, "", 1, "", LocalDate.of(2026, 9, 1), date)));

        List<Student> students = services.students().findAll();
        Student eka = students.stream().filter(s -> s.id() == 5).findFirst().orElseThrow();
        services.students().save(new Student(5, eka.name(), eka.contact(), eka.registeredOn(), false));
        assertThrows(ValidationException.class, () -> services.enrollments()
                .save(new Enrollment(null, 5, "", 2, "", date, null)));
    }
}
