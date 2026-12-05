package id.kursusku.model;

import java.time.LocalDate;

/** Murid yang alpa berturut-turut di satu kelas. since adalah tanggal alpa pertama pada rangkaian itu. */
public record AbsenceWarning(int studentId, String studentName, String courseName, int count, LocalDate since) {
}
