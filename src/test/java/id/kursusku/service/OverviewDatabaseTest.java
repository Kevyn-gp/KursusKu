package id.kursusku.service;

import id.kursusku.model.Bill;
import id.kursusku.model.Enrollment;
import id.kursusku.model.Overview;
import id.kursusku.model.Student;
import id.kursusku.model.Warning;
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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Dashboard dan penjagaan pendaftaran terhadap PostgreSQL (lihat {@link TestDatabase}). */
class OverviewDatabaseTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);

    @TempDir
    Path temp;

    private Services services;

    @BeforeEach
    void resetDatabase() throws IOException, SQLException {
        services = Services.create(TestDatabase.reset(temp));
    }

    @Test
    void overviewOfSeedData() throws Exception {
        Overview overview = services.overview().overview(TODAY);

        assertEquals(5, overview.activeStudents());
        assertEquals(0, overview.newStudents());
        assertEquals(0, overview.meetingsHeld());
        assertEquals(2, overview.studentsInArrears());
        assertEquals(0, new BigDecimal("425000").compareTo(overview.arrearsTotal()));
        assertEquals(List.of(Warning.Target.ARREARS, Warning.Target.ARREARS, Warning.Target.ATTENDANCE,
                        Warning.Target.BILLS, Warning.Target.EXPENSES, Warning.Target.EXPENSES),
                overview.warnings().stream().map(Warning::target).toList());
        assertTrue(overview.warnings().getFirst().severe());
        assertEquals(1, overview.warnings().stream().filter(Warning::severe).count());
    }

    @Test
    void overviewCountsOnlyThisMonth() throws Exception {
        Overview november = services.overview().overview(LocalDate.of(2026, 11, 30));

        assertEquals(2, november.newStudents());
        assertEquals(6, november.meetingsHeld());
        assertEquals(1, november.meetingsCancelled());
        assertEquals(0, new BigDecimal("-395000").compareTo(november.report().profit()));
    }

    @Test
    void honorPaidForADeletedMeetingIsReported() throws Exception {
        services.meetings().delete(1);

        assertTrue(services.overview().overview(TODAY).warnings().stream()
                .anyMatch(w -> w.text().startsWith("Honor Budi Santoso lebih bayar Rp75.000")));
    }

    @Test
    void enrollmentWithAttendanceCannotBeDeletedOrShrunkPastIt() throws Exception {
        // Pendaftaran 4 (Dimas) punya presensi; tagihan pendaftarannya dibuang agar hanya presensi yang menahan.
        services.bills().deletePayment(services.bills().payments(7).getFirst().id());
        assertThrows(ValidationException.class, () -> services.enrollments().delete(4));

        LocalDate start = LocalDate.of(2026, 11, 2);
        assertThrows(ValidationException.class, () -> change(4, 4, start, LocalDate.of(2026, 11, 10)));
        assertThrows(ValidationException.class, () -> change(4, 4, LocalDate.of(2026, 11, 3), null));
        assertDoesNotThrow(() -> change(4, 4, start, LocalDate.of(2026, 11, 30)));
    }

    @Test
    void startDateCannotMovePastAGrade() throws Exception {
        // Pendaftaran 3 (Citra) punya nilai tanggal 30/11/2026.
        assertThrows(ValidationException.class,
                () -> services.enrollments().save(new Enrollment(3, 3, "", 2, "",
                        LocalDate.of(2026, 12, 1), null)));
    }

    @Test
    void registrationFeeMovesToTheRemainingEnrollment() throws Exception {
        services.students().save(new Student(null, "Zaki", null, TODAY, true));
        int student = services.students().findAll().stream()
                .filter(s -> s.name().equals("Zaki")).findFirst().orElseThrow().id();
        services.enrollments().save(new Enrollment(null, student, "", 1, "", TODAY, null));
        services.enrollments().save(new Enrollment(null, student, "", 2, "", TODAY, null));

        services.enrollments().delete(enrollmentsOf(student).stream()
                .filter(e -> e.courseId() == 1).findFirst().orElseThrow().id());

        List<Bill> bills = services.bills().findAll().stream().filter(b -> b.studentId() == student).toList();
        assertEquals(1, bills.size());
        assertEquals("Bahasa Inggris", bills.getFirst().courseName());

        services.enrollments().delete(enrollmentsOf(student).getFirst().id());
        assertTrue(services.bills().findAll().stream().noneMatch(b -> b.studentId() == student));
    }

    private List<Enrollment> enrollmentsOf(int student) throws SQLException {
        return services.enrollments().findAll().stream().filter(e -> e.studentId() == student).toList();
    }

    private void change(int id, int student, LocalDate start, LocalDate end) throws Exception {
        services.enrollments().save(new Enrollment(id, student, "", 1, "", start, end));
    }
}
