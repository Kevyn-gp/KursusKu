package id.kursusku.service;

import id.kursusku.model.Arrears;
import id.kursusku.model.Bill;
import id.kursusku.model.BillStatus;
import id.kursusku.model.CategoryTotal;
import id.kursusku.model.MonthlyReport;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Hitungan keuangan tanpa database. */
class FinanceRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    private static Bill bill(int student, String type, String amount, String paid, LocalDate due) {
        return new Bill(1, student, "Murid " + student, null, "Kelas", type, null,
                new BigDecimal(amount), new BigDecimal(paid), due);
    }

    @Test
    void statusFollowsPaymentsAndDueDate() {
        assertEquals(BillStatus.PAID, bill(1, "spp", "150000", "150000", TODAY.minusYears(1)).status(TODAY));
        assertEquals(BillStatus.NOT_DUE, bill(1, "spp", "150000", "0", TODAY).status(TODAY));
        assertEquals(BillStatus.NOT_DUE, bill(1, "spp", "150000", "0", TODAY.plusDays(1)).status(TODAY));
        assertEquals(BillStatus.OVERDUE, bill(1, "spp", "150000", "149999.99", TODAY.minusDays(1)).status(TODAY));
    }

    @Test
    void severeOnlyAfterMoreThanTwoMonths() {
        Arrears exactly = BillService.findArrears(
                List.of(bill(1, "spp", "100", "0", TODAY.minusMonths(2))), TODAY).getFirst();
        Arrears more = BillService.findArrears(
                List.of(bill(1, "spp", "100", "0", TODAY.minusMonths(2).minusDays(1))), TODAY).getFirst();

        assertFalse(exactly.severe());
        assertTrue(more.severe());
        assertTrue(BillService.describe(more).startsWith("PERINGATAN KERAS"));
    }

    @Test
    void arrearsSumOnlyTheUnpaidPartOfOverdueBills() {
        List<Arrears> result = BillService.findArrears(List.of(
                bill(1, "spp", "150000", "100000", TODAY.minusDays(5)),
                bill(1, "pendaftaran", "50000", "0", TODAY.minusDays(40)),
                bill(1, "spp", "150000", "0", TODAY.plusDays(5)),       // belum jatuh tempo
                bill(2, "spp", "200000", "200000", TODAY.minusDays(90)) // lunas
        ), TODAY);

        assertEquals(1, result.size());
        assertEquals(new BigDecimal("100000"), result.getFirst().total());
        assertEquals(2, result.getFirst().billCount());
        assertEquals(TODAY.minusDays(40), result.getFirst().oldestDue());
    }

    @Test
    void sppStatusPerStudentTakesTheWorstSppBill() {
        Map<Integer, BillStatus> status = BillService.sppStatus(List.of(
                bill(1, "spp", "100", "0", TODAY.minusDays(1)),
                bill(1, "spp", "100", "0", TODAY.plusDays(1)),
                bill(2, "spp", "100", "100", TODAY.minusDays(1)),
                bill(2, "spp", "100", "0", TODAY.plusDays(1)),
                bill(3, "spp", "100", "100", TODAY),
                bill(4, "pendaftaran", "100", "0", TODAY.minusDays(1))), TODAY);

        assertEquals(Map.of(1, BillStatus.OVERDUE, 2, BillStatus.NOT_DUE, 3, BillStatus.PAID), status);
    }

    @Test
    void dueDateIsTheTenthOrSevenDaysAfterALateStart() {
        YearMonth november = YearMonth.of(2026, 11);

        assertEquals(LocalDate.of(2026, 11, 10), BillService.dueDate(november, LocalDate.of(2026, 9, 1)));
        assertEquals(LocalDate.of(2026, 11, 10), BillService.dueDate(november, LocalDate.of(2026, 11, 10)));
        assertEquals(LocalDate.of(2026, 11, 18), BillService.dueDate(november, LocalDate.of(2026, 11, 11)));
        assertEquals(LocalDate.of(2026, 12, 7), BillService.dueDate(november, LocalDate.of(2026, 11, 30)));
    }

    @Test
    void reportProfitIsRevenueMinusExpense() {
        MonthlyReport report = new MonthlyReport(YearMonth.of(2026, 11), new BigDecimal("50000"),
                new BigDecimal("250000.50"), List.of(new CategoryTotal("Listrik", new BigDecimal("350000")),
                new CategoryTotal("Sewa", new BigDecimal("0.25"))));

        assertEquals(new BigDecimal("300000.50"), report.revenue());
        assertEquals(new BigDecimal("350000.25"), report.totalExpense());
        assertEquals(new BigDecimal("-49999.75"), report.profit());
        assertEquals("-Rp49.999,75", Formats.money(report.profit()));
    }

    @Test
    void monthInput() throws ValidationException {
        assertEquals(YearMonth.of(2026, 1), Formats.parseMonth("1/2026"));
        assertEquals(YearMonth.of(2026, 12), Formats.parseMonth(" 12/2026 "));
        for (String bad : new String[]{"", "13/2026", "00/2026", "2026-12", "12/26"}) {
            assertThrows(ValidationException.class, () -> Formats.parseMonth(bad), bad);
        }
    }
}
