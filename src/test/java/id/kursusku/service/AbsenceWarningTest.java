package id.kursusku.service;

import id.kursusku.model.AbsenceWarning;
import id.kursusku.model.AttendanceRecord;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AbsenceWarningTest {

    private static List<AttendanceRecord> history(int student, int course, String... statuses) {
        List<AttendanceRecord> records = new ArrayList<>();
        for (int week = 0; week < statuses.length; week++) {
            records.add(new AttendanceRecord(student, "Murid " + student, course, "Kelas " + course,
                    LocalDate.of(2026, 10, 5).plusWeeks(week), statuses[week]));
        }
        return records;
    }

    private static List<AbsenceWarning> warnings(List<AttendanceRecord> records) {
        return MeetingService.findWarnings(records);
    }

    @Test
    void threeConsecutiveAbsencesTriggerAWarning() {
        List<AbsenceWarning> result = warnings(history(1, 1, "hadir", "alpa", "alpa", "alpa"));

        assertEquals(List.of(new AbsenceWarning(1, "Murid 1", "Kelas 1", 3, LocalDate.of(2026, 10, 12))), result);
    }

    @Test
    void longerStreakIsCounted() {
        assertEquals(5, warnings(history(1, 1, "alpa", "alpa", "alpa", "alpa", "alpa")).getFirst().count());
    }

    @Test
    void twoAbsencesAreNotEnough() {
        assertTrue(warnings(history(1, 1, "alpa", "alpa")).isEmpty());
        assertTrue(warnings(List.of()).isEmpty());
    }

    @Test
    void excusedOrPresentBreaksTheStreak() {
        for (String status : List.of("hadir", "izin", "sakit")) {
            assertTrue(warnings(history(1, 1, "alpa", "alpa", status, "alpa")).isEmpty(), status);
        }
    }

    @Test
    void warningDisappearsOnceTheStudentReturns() {
        assertTrue(warnings(history(1, 1, "alpa", "alpa", "alpa", "hadir")).isEmpty());
    }

    @Test
    void absencesAreCountedPerStudentAndPerClass() {
        List<AttendanceRecord> records = new ArrayList<>();
        records.addAll(history(1, 1, "alpa", "alpa"));
        records.addAll(history(1, 2, "alpa"));        // kelas lain tidak digabung
        records.addAll(history(2, 1, "alpa"));        // murid lain tidak digabung
        records.addAll(history(3, 1, "alpa", "alpa", "alpa"));

        assertEquals(List.of(3), warnings(records).stream().map(AbsenceWarning::studentId).toList());
    }
}
