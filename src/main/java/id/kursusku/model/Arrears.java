package id.kursusku.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Rangkuman tunggakan seorang murid. severe: tagihan tertua lewat jatuh tempo lebih dari 2 bulan. */
public record Arrears(int studentId, String studentName, String contact, int billCount, BigDecimal total,
                      LocalDate oldestDue, boolean severe) {
}
