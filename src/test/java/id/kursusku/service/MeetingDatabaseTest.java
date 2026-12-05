package id.kursusku.service;

import id.kursusku.model.AbsenceWarning;
import id.kursusku.model.Enrollment;
import id.kursusku.model.Grade;
import id.kursusku.model.Meeting;
import id.kursusku.model.RosterEntry;
import id.kursusku.model.Teacher;
import id.kursusku.util.DbErrors;
import id.kursusku.util.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pertemuan, honor, presensi, peringatan, dan nilai terhadap PostgreSQL (lihat {@link TestDatabase}). */
class MeetingDatabaseTest {

    // Data contoh: jadwal 1 (Senin, kelas 1, guru 1) berisi murid 1, 2, 4. Pertemuan 1-4 tanggal
    // 2, 9, 16, 23 November 2026. Murid 2 alpa pada 9, 16, dan 23 November.
    private static final LocalDate NOV_30 = LocalDate.of(2026, 11, 30);

    @TempDir
    Path temp;

    private Services services;

    @BeforeEach
    void resetDatabase() throws IOException, SQLException {
        services = Services.create(TestDatabase.reset(temp));
    }

    private Meeting meetingOn(LocalDate date, int scheduleId) throws SQLException {
        return services.meetings().findAll().stream()
                .filter(m -> m.scheduleId() == scheduleId && m.date().equals(date))
                .findFirst().orElseThrow();
    }

    private void record(Integer id, LocalDate date, int teacher, Map<Integer, String> attendance)
            throws Exception {
        services.meetings().save(id, 1, date, teacher, true, attendance);
    }

    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "honor " + actual);
    }

    @Test
    void seedStudentWithThreeAbsencesIsWarned() throws Exception {
        List<AbsenceWarning> warnings = services.meetings().absenceWarnings();

        assertEquals(List.of(new AbsenceWarning(2, "Bunga Lestari", "Matematika SMP", 3,
                LocalDate.of(2026, 11, 9))), warnings);
    }

    @Test
    void warningFollowsNewAndCorrectedAttendance() throws Exception {
        record(null, NOV_30, 1, Map.of(1, "alpa", 2, "alpa", 4, "hadir"));
        assertEquals(4, services.meetings().absenceWarnings().getFirst().count());

        // Koreksi pertemuan terakhir: murid 2 ternyata hadir.
        record(meetingOn(NOV_30, 1).id(), NOV_30, 1, Map.of(1, "alpa", 2, "hadir", 4, "hadir"));
        assertTrue(services.meetings().absenceWarnings().isEmpty());

        // Pertemuan dihapus: rangkaian tiga alpa kembali.
        services.meetings().delete(meetingOn(NOV_30, 1).id());
        assertEquals(3, services.meetings().absenceWarnings().getFirst().count());
    }

    @Test
    void warningIgnoresEndedEnrollmentAndInactiveStudent() throws Exception {
        services.enrollments().save(new Enrollment(2, 2, "", 1, "",
                LocalDate.of(2026, 9, 3), LocalDate.of(2026, 11, 30)));

        assertTrue(services.meetings().absenceWarnings().isEmpty());
    }

    @Test
    void honorIsTheRateOfWhoeverAttendedAndStaysAfterRateChanges() throws Exception {
        record(null, NOV_30, 3, Map.of(1, "hadir"));          // pengganti: Joko, tarif 80.000
        Meeting substitute = meetingOn(NOV_30, 1);
        assertMoney("80000", substitute.honor());
        assertTrue(substitute.substitute());

        services.teachers().save(new Teacher(1, "Budi Santoso", null, new BigDecimal("99000"), true));
        services.teachers().save(new Teacher(3, "Joko Widodo", null, new BigDecimal("99000"), true));
        record(substitute.id(), NOV_30, 3, Map.of(1, "izin")); // hanya presensi diubah
        assertMoney("80000", meetingOn(NOV_30, 1).honor());
        assertMoney("75000", meetingOn(LocalDate.of(2026, 11, 2), 1).honor());

        record(substitute.id(), NOV_30, 1, Map.of(1, "izin")); // guru diganti: tarif guru itu sekarang
        assertMoney("99000", meetingOn(NOV_30, 1).honor());
    }

    @Test
    void cancelledMeetingHasNoHonorAndNoAttendance() throws Exception {
        services.meetings().save(null, 1, NOV_30, 1, false, Map.of());
        assertMoney("0", meetingOn(NOV_30, 1).honor());

        assertThrows(ValidationException.class,
                () -> services.meetings().save(null, 1, LocalDate.of(2026, 10, 26), 1, false, Map.of(1, "hadir")));
        // Pertemuan yang sudah punya presensi tidak diam-diam dibatalkan.
        assertThrows(ValidationException.class,
                () -> services.meetings().save(1, 1, LocalDate.of(2026, 11, 2), 1, false, Map.of()));
    }

    @Test
    void invalidMeetingsAreRejected() {
        assertThrows(ValidationException.class,        // bukan hari Senin
                () -> record(null, LocalDate.of(2026, 12, 1), 1, Map.of()));
        assertThrows(ValidationException.class,        // masa depan
                () -> record(null, LocalDate.of(2099, 1, 5), 1, Map.of()));
        assertThrows(ValidationException.class,        // murid 3 bukan peserta kelas ini
                () -> record(null, NOV_30, 1, Map.of(3, "hadir")));
        assertThrows(ValidationException.class,
                () -> record(null, NOV_30, 1, Map.of(1, "bolos")));
        SQLException duplicate = assertThrows(SQLException.class,
                () -> record(null, LocalDate.of(2026, 11, 2), 1, Map.of()));
        assertEquals("Pertemuan untuk jadwal ini pada tanggal tersebut sudah dicatat.",
                DbErrors.message(duplicate));
    }

    @Test
    void failedSaveLeavesNothingBehind() throws Exception {
        assertThrows(SQLException.class, () -> record(null, LocalDate.of(2026, 11, 2), 1, Map.of(1, "alpa")));

        assertEquals(7, services.meetings().findAll().size());
        assertEquals("hadir", status(services.meetings().roster(1, LocalDate.of(2026, 11, 2), 1), 1));
    }

    @Test
    void rosterContainsOnlyStudentsEnrolledOnThatDate() throws Exception {
        List<Integer> september = services.meetings().roster(1, LocalDate.of(2026, 9, 7), null)
                .stream().map(RosterEntry::studentId).toList();

        assertEquals(List.of(1, 2), september);        // murid 4 baru mulai November
    }

    @Test
    void enrollmentWithAttendanceCannotChangeClass() {
        assertThrows(ValidationException.class, () -> services.enrollments()
                .save(new Enrollment(5, 5, "", 2, "", LocalDate.of(2026, 11, 5), null)));
    }

    @Test
    void grades() throws Exception {
        LocalDate date = LocalDate.of(2026, 12, 1);
        services.grades().save(new Grade(null, 1, "", "", " Tugas ", new BigDecimal("92.5"), date));
        Grade saved = services.grades().findAll().stream()
                .filter(g -> g.kind().equals("Tugas")).findFirst().orElseThrow();
        assertEquals("Andi Pratama", saved.studentName());

        services.grades().save(new Grade(saved.id(), 1, "", "", "Tugas", new BigDecimal("100"), date));
        services.grades().delete(saved.id());
        assertEquals(3, services.grades().findAll().size());

        assertThrows(ValidationException.class, () -> services.grades()
                .save(new Grade(null, 1, "", "", "Kuis", new BigDecimal("100.01"), date)));
        assertThrows(ValidationException.class, () -> services.grades()
                .save(new Grade(null, 1, "", "", "  ", BigDecimal.TEN, date)));
        assertThrows(ValidationException.class, () -> services.grades()     // sebelum mulai kelas
                .save(new Grade(null, 1, "", "", "Kuis", BigDecimal.TEN, LocalDate.of(2026, 8, 31))));
    }

    private static String status(List<RosterEntry> roster, int studentId) {
        return roster.stream().filter(e -> e.studentId() == studentId).findFirst().orElseThrow().status();
    }
}
