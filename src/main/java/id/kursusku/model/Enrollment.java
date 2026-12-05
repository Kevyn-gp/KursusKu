package id.kursusku.model;

import java.time.LocalDate;

/** Satu baris tabel pendaftaran. Nama hanya untuk ditampilkan; endDate boleh null. */
public record Enrollment(Integer id, int studentId, String studentName, int courseId, String courseName,
                         LocalDate startDate, LocalDate endDate) {
}
