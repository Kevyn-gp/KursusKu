package id.kursusku.dao;

import id.kursusku.model.CategoryTotal;
import id.kursusku.model.Expense;
import id.kursusku.model.HonorBalance;
import id.kursusku.util.Database;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class ExpenseDao extends BaseDao {

    public ExpenseDao(Database database) {
        super(database);
    }

    public List<Expense> findAll() throws SQLException {
        return query("""
                SELECT e.id, e.kategori, e.tanggal, e.jumlah, e.keterangan, e.guru_id, g.nama AS guru
                FROM pengeluaran e
                LEFT JOIN guru g ON g.id = e.guru_id
                ORDER BY e.tanggal DESC, e.id DESC
                """, row -> new Expense(row.getInt("id"), row.getString("kategori"),
                row.getObject("tanggal", LocalDate.class), row.getBigDecimal("jumlah"),
                row.getString("keterangan"), row.getObject("guru_id", Integer.class), row.getString("guru")));
    }

    public void insert(Expense e) throws SQLException {
        execute("INSERT INTO pengeluaran (kategori, tanggal, jumlah, keterangan, guru_id) VALUES (?, ?, ?, ?, ?)",
                e.category(), e.date(), e.amount(), e.note(), e.teacherId());
    }

    public void update(Expense e) throws SQLException {
        execute("UPDATE pengeluaran SET kategori = ?, tanggal = ?, jumlah = ?, keterangan = ?, guru_id = ? "
                        + "WHERE id = ?",
                e.category(), e.date(), e.amount(), e.note(), e.teacherId(), e.id());
    }

    public void delete(int id) throws SQLException {
        execute("DELETE FROM pengeluaran WHERE id = ?", id);
    }

    /** Honor seluruh waktu per guru. excludeExpenseId: pengeluaran yang sedang diubah (0 jika tidak ada). */
    public List<HonorBalance> honorBalances(String honorCategory, int excludeExpenseId) throws SQLException {
        return query("""
                SELECT g.id, g.nama,
                       COALESCE((SELECT SUM(pt.honor) FROM pertemuan pt WHERE pt.guru_id = g.id), 0) AS honor,
                       COALESCE((SELECT SUM(e.jumlah) FROM pengeluaran e
                                 WHERE e.guru_id = g.id AND e.kategori = ? AND e.id <> ?), 0) AS dibayar
                FROM guru g
                ORDER BY g.nama, g.id
                """, row -> new HonorBalance(row.getInt("id"), row.getString("nama"),
                row.getBigDecimal("honor"), row.getBigDecimal("dibayar")), honorCategory, excludeExpenseId);
    }

    /** Pembayaran yang diterima pada rentang tanggal, untuk jenis tagihan tertentu. */
    public BigDecimal revenue(String billType, LocalDate from, LocalDate to) throws SQLException {
        return query("""
                SELECT COALESCE(SUM(b.jumlah), 0) FROM pembayaran b
                JOIN tagihan t ON t.id = b.tagihan_id
                WHERE t.jenis = ? AND b.tanggal BETWEEN ? AND ?
                """, row -> row.getBigDecimal(1), billType, from, to).getFirst();
    }

    public List<CategoryTotal> expensesByCategory(LocalDate from, LocalDate to) throws SQLException {
        return query("""
                SELECT kategori, SUM(jumlah) AS total FROM pengeluaran
                WHERE tanggal BETWEEN ? AND ?
                GROUP BY kategori ORDER BY total DESC, kategori
                """, row -> new CategoryTotal(row.getString("kategori"), row.getBigDecimal("total")), from, to);
    }
}
