package id.kursusku.service;

import id.kursusku.model.Arrears;
import id.kursusku.model.Bill;
import id.kursusku.model.Enrollment;
import id.kursusku.model.Expense;
import id.kursusku.model.HonorBalance;
import id.kursusku.model.MonthlyReport;
import id.kursusku.model.Student;
import id.kursusku.util.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tagihan, pembayaran, honor, dan laporan terhadap PostgreSQL (lihat {@link TestDatabase}). */
class FinanceDatabaseTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);
    private static final YearMonth NOVEMBER = YearMonth.of(2026, 11);
    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);

    @TempDir
    Path temp;

    private Services services;

    @BeforeEach
    void resetDatabase() throws IOException, SQLException {
        services = Services.create(TestDatabase.reset(temp));
    }

    private static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "jumlah " + actual);
    }

    private List<Bill> billsOf(int student) throws SQLException {
        return services.bills().findAll().stream().filter(b -> b.studentId() == student).toList();
    }

    private Bill bill(int id) throws SQLException {
        return services.bills().findAll().stream().filter(b -> b.id() == id).findFirst().orElseThrow();
    }

    private int newStudent() throws Exception {
        services.students().save(new Student(null, "Zaki", null, TODAY, true));
        return services.students().findAll().stream()
                .filter(s -> s.name().equals("Zaki")).findFirst().orElseThrow().id();
    }

    private void enroll(int student, int course, LocalDate start) throws Exception {
        services.enrollments().save(new Enrollment(null, student, "", course, "", start, null));
    }

    @Test
    void monthlyBillsAreCreatedOnce() throws Exception {
        assertEquals(3, services.bills().missingSpp(DECEMBER));

        assertEquals(3, services.bills().generate(DECEMBER, TODAY));
        assertEquals(0, services.bills().generate(DECEMBER, TODAY));

        assertEquals(0, services.bills().missingSpp(DECEMBER));
        assertEquals(11, services.bills().findAll().size());
        Bill english = billsOf(3).stream().filter(b -> DECEMBER.atDay(1).equals(b.period())).findFirst()
                .orElseThrow();
        assertMoney("225000", english.amount());
        assertEquals(LocalDate.of(2026, 12, 10), english.dueDate());
    }

    @Test
    void generationRespectsEndDateInactiveStudentsAndFutureLimit() throws Exception {
        services.enrollments().save(new Enrollment(2, 2, "", 1, "",
                LocalDate.of(2026, 9, 3), LocalDate.of(2026, 11, 30)));   // berhenti November
        services.students().save(new Student(3, "Citra Dewi", null, TODAY, false));

        assertEquals(1, services.bills().generate(DECEMBER, TODAY));      // hanya murid 4
        assertThrows(ValidationException.class,
                () -> services.bills().generate(YearMonth.of(2027, 2), TODAY));
    }

    @Test
    void registrationFeeIsChargedOncePerStudent() throws Exception {
        int student = newStudent();
        enroll(student, 1, LocalDate.of(2026, 11, 20));
        enroll(student, 2, LocalDate.of(2026, 11, 25));

        List<Bill> bills = billsOf(student);
        assertEquals(1, bills.size());
        assertEquals("pendaftaran", bills.getFirst().type());
        assertMoney("50000", bills.getFirst().amount());
        assertEquals(LocalDate.of(2026, 11, 20), bills.getFirst().dueDate());

        services.bills().generate(NOVEMBER, TODAY);
        assertEquals(1, billsOf(student).stream().filter(b -> b.type().equals("pendaftaran")).count());
        assertEquals(List.of(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 2)),
                billsOf(student).stream().filter(b -> b.type().equals("spp")).map(Bill::dueDate).sorted().toList());
    }

    @Test
    void oldStudentWithoutAFeeBillIsNotChargedForAnExtraClass() throws Exception {
        enroll(2, 2, LocalDate.of(2026, 12, 1));

        assertTrue(billsOf(2).stream().noneMatch(b -> b.type().equals("pendaftaran")));
    }

    @Test
    void deletingAMistakenEnrollmentRemovesItsUnpaidFee() throws Exception {
        int student = newStudent();
        enroll(student, 1, TODAY);
        int enrollment = services.enrollments().findAll().stream()
                .filter(e -> e.studentId() == student).findFirst().orElseThrow().id();
        // Kelas boleh dikoreksi selama biaya pendaftarannya belum dibayar.
        assertDoesNotThrow(() -> services.enrollments()
                .save(new Enrollment(enrollment, student, "", 2, "", TODAY, null)));

        services.enrollments().delete(enrollment);
        assertTrue(billsOf(student).isEmpty());

        assertThrows(ValidationException.class, () -> services.enrollments().delete(1)); // sudah ada presensi
        assertEquals(3, billsOf(1).size());
    }

    @Test
    void partialAndFullPayments() throws Exception {
        LocalDate paidOn = LocalDate.of(2026, 12, 1);
        services.bills().pay(8, paidOn, new BigDecimal("100000"), "tunai");
        assertMoney("200000", bill(8).remaining());

        assertThrows(ValidationException.class,
                () -> services.bills().pay(8, paidOn, new BigDecimal("200000.01"), "tunai"));
        assertThrows(ValidationException.class,
                () -> services.bills().pay(8, paidOn, BigDecimal.ZERO, "tunai"));
        assertThrows(ValidationException.class,
                () -> services.bills().pay(8, LocalDate.of(2099, 1, 1), BigDecimal.ONE, "tunai"));

        services.bills().pay(8, paidOn, new BigDecimal("200000"), "transfer");
        assertMoney("0", bill(8).remaining());
        assertThrows(ValidationException.class,
                () -> services.bills().pay(8, paidOn, BigDecimal.ONE, "tunai"));

        services.bills().deletePayment(services.bills().payments(8).getFirst().id());
        assertMoney("100000", bill(8).remaining());
    }

    @Test
    void billsWithPaymentsAreProtected() throws Exception {
        LocalDate due = LocalDate.of(2026, 11, 20);
        assertThrows(ValidationException.class, () -> services.bills().delete(6));
        assertThrows(ValidationException.class, () -> services.bills().update(6, new BigDecimal("1"), due));
        services.bills().update(6, new BigDecimal("225000"), due);          // jatuh tempo saja
        services.bills().update(8, new BigDecimal("150000"), due);          // belum dibayar
        assertMoney("150000", bill(8).amount());
        services.bills().delete(8);
        assertEquals(7, services.bills().findAll().size());
    }

    @Test
    void arrearsFromSeedData() throws Exception {
        List<Arrears> arrears = services.bills().arrears(TODAY);

        assertEquals(List.of(2, 3), arrears.stream().map(Arrears::studentId).toList());
        assertMoney("300000", arrears.get(0).total());
        assertTrue(arrears.get(0).severe());
        assertMoney("125000", arrears.get(1).total());
        assertTrue(!arrears.get(1).severe());
    }

    @Test
    void honorCannotBePaidTwice() throws Exception {
        List<HonorBalance> balances = services.expenses().honorBalances();
        HonorBalance sari = balances.stream().filter(b -> b.teacherId() == 2).findFirst().orElseThrow();
        assertMoney("180000", sari.remaining());
        assertThrows(ValidationException.class, () -> pay(null, 1, "1"));      // Budi sudah lunas
        assertThrows(ValidationException.class, () -> pay(null, 2, "180001"));

        pay(null, 2, "180000");
        assertThrows(ValidationException.class, () -> pay(null, 2, "1"));

        Expense saved = services.expenses().findAll().stream()
                .filter(e -> Integer.valueOf(2).equals(e.teacherId())).findFirst().orElseThrow();
        assertEquals("Honor guru", saved.category());
        pay(saved.id(), 2, "100000");                                          // mengoreksi pembayaran
        pay(null, 2, "80000");
        assertThrows(ValidationException.class, () -> services.expenses()
                .save(new Expense(null, "Honor guru", TODAY.minusDays(1), BigDecimal.ONE, null, null, null)));
    }

    private void pay(Integer id, int teacher, String amount) throws Exception {
        services.expenses().save(new Expense(id, "honor guru", LocalDate.of(2026, 12, 1),
                new BigDecimal(amount), " ", teacher, null));
    }

    @Test
    void monthlyReport() throws Exception {
        MonthlyReport november = services.expenses().report(NOVEMBER);
        assertMoney("250000", november.sppRevenue());
        assertMoney("50000", november.registrationRevenue());
        assertMoney("300000", november.revenue());
        assertMoney("695000", november.totalExpense());
        assertMoney("-395000", november.profit());

        // Pelunasan tunggakan September masuk omset bulan uangnya diterima.
        services.bills().pay(4, LocalDate.of(2026, 12, 2), new BigDecimal("150000"), "tunai");
        MonthlyReport december = services.expenses().report(DECEMBER);
        assertMoney("150000", december.revenue());
        assertMoney("0", december.totalExpense());
        assertMoney("50000", services.expenses().report(YearMonth.of(2026, 9)).revenue());
        assertMoney("0", services.expenses().report(YearMonth.of(2025, 1)).profit());
    }
}
