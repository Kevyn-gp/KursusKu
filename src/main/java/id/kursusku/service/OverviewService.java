package id.kursusku.service;

import id.kursusku.model.AbsenceWarning;
import id.kursusku.model.Arrears;
import id.kursusku.model.HonorBalance;
import id.kursusku.model.Meeting;
import id.kursusku.model.Overview;
import id.kursusku.model.Student;
import id.kursusku.model.Warning;
import id.kursusku.util.Formats;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Mengumpulkan ringkasan bulan berjalan dan semua peringatan untuk dashboard. */
public class OverviewService {

    private final StudentService students;
    private final MeetingService meetings;
    private final BillService bills;
    private final ExpenseService expenses;

    public OverviewService(StudentService students, MeetingService meetings, BillService bills,
                           ExpenseService expenses) {
        this.students = students;
        this.meetings = meetings;
        this.bills = bills;
        this.expenses = expenses;
    }

    public Overview overview(LocalDate today) throws SQLException {
        YearMonth month = YearMonth.from(today);
        List<Student> allStudents = students.findAll();
        List<Meeting> thisMonth = meetings.findAll().stream()
                .filter(m -> YearMonth.from(m.date()).equals(month)).toList();
        int held = (int) thisMonth.stream().filter(Meeting::teacherPresent).count();
        List<Arrears> arrears = bills.arrears(today);

        return new Overview(expenses.report(month),
                (int) allStudents.stream().filter(Student::active).count(),
                (int) allStudents.stream().filter(s -> YearMonth.from(s.registeredOn()).equals(month)).count(),
                held,
                thisMonth.size() - held,
                arrears.size(),
                arrears.stream().map(Arrears::total).reduce(BigDecimal.ZERO, BigDecimal::add),
                warnings(month, arrears, meetings.absenceWarnings(), bills.missingSpp(month),
                        expenses.honorBalances()));
    }

    /** Urutan: peringatan keras, tunggakan lain, absen, tagihan yang belum dibuat, lalu honor. */
    static List<Warning> warnings(YearMonth month, List<Arrears> arrears, List<AbsenceWarning> absences,
                                  int missingSpp, List<HonorBalance> honor) {
        List<Warning> result = new ArrayList<>();
        // sorted() stabil, jadi urutan jatuh tempo terlama tetap berlaku di tiap kelompok.
        arrears.stream().sorted((a, b) -> Boolean.compare(b.severe(), a.severe()))
                .forEach(a -> result.add(new Warning(a.severe(), BillService.describe(a), Warning.Target.ARREARS)));
        absences.forEach(w -> result.add(
                new Warning(false, MeetingService.describe(w), Warning.Target.ATTENDANCE)));
        if (missingSpp > 0) {
            result.add(new Warning(false, missingSpp + " pendaftaran belum punya tagihan SPP "
                    + Formats.month(month) + ".", Warning.Target.BILLS));
        }
        for (HonorBalance balance : honor) {
            if (balance.remaining().signum() != 0) {
                result.add(new Warning(false, ExpenseService.describe(balance), Warning.Target.EXPENSES));
            }
        }
        return result;
    }
}
