package id.kursusku.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Satu baris tabel pengeluaran. teacherId boleh null; teacherName hanya untuk ditampilkan. */
public record Expense(Integer id, String category, LocalDate date, BigDecimal amount, String note,
                      Integer teacherId, String teacherName) {
}
