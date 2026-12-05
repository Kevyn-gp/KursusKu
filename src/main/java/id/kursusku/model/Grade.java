package id.kursusku.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Satu baris tabel nilai. Nama murid dan kelas hanya untuk ditampilkan. */
public record Grade(Integer id, int enrollmentId, String studentName, String courseName, String kind,
                    BigDecimal score, LocalDate date) {
}
