package id.kursusku.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Ringkasan bulan berjalan untuk dashboard.
 *
 * @param newStudents    murid yang tanggal daftarnya di bulan ini
 * @param meetingsHeld   pertemuan bulan ini yang dihadiri guru
 * @param arrearsTotal   seluruh tunggakan saat ini, bukan hanya bulan ini
 */
public record Overview(MonthlyReport report, int activeStudents, int newStudents, int meetingsHeld,
                       int meetingsCancelled, int studentsInArrears, BigDecimal arrearsTotal,
                       List<Warning> warnings) {
}
