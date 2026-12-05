package id.kursusku.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Satu baris tabel tagihan beserta total pembayarannya. type: pendaftaran atau spp;
 * period adalah tanggal 1 bulan yang ditagih (null untuk pendaftaran). Status tidak disimpan.
 */
public record Bill(Integer id, int studentId, String studentName, String studentContact, String courseName,
                   String type, LocalDate period, BigDecimal amount, BigDecimal paid, LocalDate dueDate) {

    public BigDecimal remaining() {
        return amount.subtract(paid).max(BigDecimal.ZERO);
    }

    /** Menunggak baru mulai sehari setelah jatuh tempo. */
    public BillStatus status(LocalDate today) {
        if (remaining().signum() == 0) {
            return BillStatus.PAID;
        }
        return dueDate.isBefore(today) ? BillStatus.OVERDUE : BillStatus.NOT_DUE;
    }
}
