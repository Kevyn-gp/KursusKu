package id.kursusku.model;

import java.time.LocalDate;

/** Satu catatan presensi beserta murid dan kelasnya, dipakai untuk menghitung peringatan. */
public record AttendanceRecord(int studentId, String studentName, int courseId, String courseName,
                               LocalDate date, String status) {
}
