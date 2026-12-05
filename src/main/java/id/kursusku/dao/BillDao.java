package id.kursusku.dao;

import id.kursusku.model.Bill;
import id.kursusku.model.Payment;
import id.kursusku.util.Database;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Formats;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class BillDao extends BaseDao {

    private static final String SELECT = """
            SELECT t.id, t.murid_id, m.nama AS murid, m.kontak, k.nama AS kelas, t.jenis, t.periode,
                   t.jumlah, t.jatuh_tempo,
                   COALESCE((SELECT SUM(b.jumlah) FROM pembayaran b WHERE b.tagihan_id = t.id), 0) AS dibayar
            FROM tagihan t
            JOIN murid m ON m.id = t.murid_id
            JOIN pendaftaran p ON p.id = t.pendaftaran_id
            JOIN kelas k ON k.id = p.kelas_id
            """;

    /** Pendaftaran yang berjalan pada suatu bulan, beserta tarif SPP kelasnya. */
    public record Billable(int enrollmentId, int studentId, LocalDate startDate, BigDecimal monthlyFee) {
    }

    /** Tagihan yang akan dibuat. */
    public record NewBill(int studentId, int enrollmentId, String type, LocalDate period, BigDecimal amount,
                          LocalDate dueDate) {
    }

    private final Database database;

    public BillDao(Database database) {
        super(database);
        this.database = database;
    }

    public List<Bill> findAll() throws SQLException {
        return query(SELECT + "ORDER BY t.jatuh_tempo DESC, m.nama, t.id", BillDao::map);
    }

    public List<Bill> findById(int id) throws SQLException {
        return query(SELECT + "WHERE t.id = ?", BillDao::map, id);
    }

    public List<Billable> billable(LocalDate monthStart, LocalDate monthEnd) throws SQLException {
        return query("""
                SELECT p.id, p.murid_id, p.tgl_mulai, k.tarif_spp
                FROM pendaftaran p
                JOIN murid m ON m.id = p.murid_id
                JOIN kelas k ON k.id = p.kelas_id
                WHERE m.aktif AND p.tgl_mulai <= ? AND (p.tgl_selesai IS NULL OR p.tgl_selesai >= ?)
                ORDER BY p.id
                """, row -> new Billable(row.getInt("id"), row.getInt("murid_id"),
                row.getObject("tgl_mulai", LocalDate.class), row.getBigDecimal("tarif_spp")),
                monthEnd, monthStart);
    }

    /** Murid aktif tanpa tagihan pendaftaran yang pendaftaran pertamanya jatuh pada rentang tanggal ini. */
    public List<Billable> firstEnrollmentsWithoutFee(LocalDate monthStart, LocalDate monthEnd) throws SQLException {
        return query("""
                SELECT * FROM (
                    SELECT DISTINCT ON (p.murid_id) p.id, p.murid_id, p.tgl_mulai
                    FROM pendaftaran p
                    JOIN murid m ON m.id = p.murid_id
                    WHERE m.aktif AND NOT EXISTS (
                        SELECT 1 FROM tagihan t WHERE t.murid_id = p.murid_id AND t.jenis = 'pendaftaran')
                    ORDER BY p.murid_id, p.tgl_mulai, p.id) pertama
                WHERE tgl_mulai BETWEEN ? AND ?
                """, row -> new Billable(row.getInt("id"), row.getInt("murid_id"),
                row.getObject("tgl_mulai", LocalDate.class), null), monthStart, monthEnd);
    }

    /** Jumlah pendaftaran yang berjalan pada bulan itu tetapi belum punya tagihan SPP. */
    public int missingSpp(LocalDate monthStart, LocalDate monthEnd) throws SQLException {
        return query("""
                SELECT COUNT(*) FROM pendaftaran p
                JOIN murid m ON m.id = p.murid_id
                WHERE m.aktif AND p.tgl_mulai <= ? AND (p.tgl_selesai IS NULL OR p.tgl_selesai >= ?)
                  AND NOT EXISTS (SELECT 1 FROM tagihan t
                                  WHERE t.pendaftaran_id = p.id AND t.jenis = 'spp' AND t.periode = ?)
                """, row -> row.getInt(1), monthEnd, monthStart, monthStart).getFirst();
    }

    /** Membuat tagihan dalam satu transaksi; yang sudah ada dilewati. Mengembalikan jumlah yang dibuat. */
    public int insertMissing(List<NewBill> bills) throws SQLException {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            int created = 0;
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO tagihan (murid_id, pendaftaran_id, jenis, periode, jumlah, jatuh_tempo) "
                            + "VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING")) {
                for (NewBill bill : bills) {
                    statement.setInt(1, bill.studentId());
                    statement.setInt(2, bill.enrollmentId());
                    statement.setString(3, bill.type());
                    statement.setObject(4, bill.period(), java.sql.Types.DATE);
                    statement.setBigDecimal(5, bill.amount());
                    statement.setObject(6, bill.dueDate());
                    created += statement.executeUpdate();
                }
                connection.commit();
                return created;
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    public void update(int id, BigDecimal amount, LocalDate dueDate) throws SQLException {
        execute("UPDATE tagihan SET jumlah = ?, jatuh_tempo = ? WHERE id = ?", amount, dueDate, id);
    }

    public void delete(int id) throws SQLException {
        execute("DELETE FROM tagihan WHERE id = ?", id);
    }

    public List<Payment> payments(int billId) throws SQLException {
        return query("SELECT id, tagihan_id, tanggal, jumlah, metode FROM pembayaran "
                        + "WHERE tagihan_id = ? ORDER BY tanggal, id",
                row -> new Payment(row.getInt("id"), row.getInt("tagihan_id"),
                        row.getObject("tanggal", LocalDate.class), row.getBigDecimal("jumlah"),
                        row.getString("metode")), billId);
    }

    /** Baris tagihan dikunci selama pemeriksaan agar total pembayaran tidak mungkin melebihi tagihan. */
    public void addPayment(Payment payment) throws SQLException, ValidationException {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                BigDecimal amount = single(connection,
                        "SELECT jumlah FROM tagihan WHERE id = ? FOR UPDATE", payment.billId());
                if (amount == null) {
                    throw new ValidationException("Tagihan ini sudah dihapus.");
                }
                BigDecimal remaining = amount.subtract(single(connection,
                        "SELECT COALESCE(SUM(jumlah), 0) FROM pembayaran WHERE tagihan_id = ?", payment.billId()));
                if (payment.amount().compareTo(remaining) > 0) {
                    throw new ValidationException(remaining.signum() <= 0 ? "Tagihan ini sudah lunas."
                            : "Pembayaran melebihi sisa tagihan (" + Formats.money(remaining) + ").");
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO pembayaran (tagihan_id, tanggal, jumlah, metode) VALUES (?, ?, ?, ?)")) {
                    statement.setInt(1, payment.billId());
                    statement.setObject(2, payment.date());
                    statement.setBigDecimal(3, payment.amount());
                    statement.setString(4, payment.method());
                    statement.executeUpdate();
                }
                connection.commit();
            } catch (SQLException | ValidationException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    public void deletePayment(int id) throws SQLException {
        execute("DELETE FROM pembayaran WHERE id = ?", id);
    }

    private static BigDecimal single(Connection connection, String sql, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getBigDecimal(1) : null;
            }
        }
    }

    private static Bill map(ResultSet row) throws SQLException {
        return new Bill(row.getInt("id"), row.getInt("murid_id"), row.getString("murid"), row.getString("kontak"),
                row.getString("kelas"), row.getString("jenis"), row.getObject("periode", LocalDate.class),
                row.getBigDecimal("jumlah"), row.getBigDecimal("dibayar"),
                row.getObject("jatuh_tempo", LocalDate.class));
    }
}
