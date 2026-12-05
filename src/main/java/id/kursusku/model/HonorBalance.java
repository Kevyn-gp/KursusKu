package id.kursusku.model;

import java.math.BigDecimal;

/** Honor seorang guru: accrued dari pertemuan, paid dari pengeluaran berkategori honor. */
public record HonorBalance(int teacherId, String teacherName, BigDecimal accrued, BigDecimal paid) {

    /** Negatif berarti lebih bayar (misalnya pertemuan dihapus setelah honornya dibayar). */
    public BigDecimal remaining() {
        return accrued.subtract(paid);
    }
}
