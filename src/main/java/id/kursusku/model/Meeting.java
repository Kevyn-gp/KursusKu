package id.kursusku.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Satu baris tabel pertemuan. teacherId adalah guru yang bertugas (bisa pengganti);
 * honor menyimpan tarif saat pertemuan dicatat. Nama dan jam hanya untuk ditampilkan.
 */
public record Meeting(Integer id, int scheduleId, LocalDate date, int teacherId, boolean teacherPresent,
                      BigDecimal honor, String courseName, String teacherName, LocalTime start,
                      boolean substitute) {
}
