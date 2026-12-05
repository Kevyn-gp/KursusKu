package id.kursusku.dao;

import id.kursusku.model.Enrollment;
import id.kursusku.util.Database;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class EnrollmentDao extends BaseDao {

    private static final String SELECT = """
            SELECT p.id, p.murid_id, m.nama AS murid, p.kelas_id, k.nama AS kelas, p.tgl_mulai, p.tgl_selesai
            FROM pendaftaran p
            JOIN murid m ON m.id = p.murid_id
            JOIN kelas k ON k.id = p.kelas_id
            """;

    private final Database database;

    public EnrollmentDao(Database database) {
        super(database);
        this.database = database;
    }

    public List<Enrollment> findAll() throws SQLException {
        return query(SELECT + "ORDER BY m.nama, k.nama, p.tgl_mulai", EnrollmentDao::map);
    }

    public List<Enrollment> findById(int id) throws SQLException {
        return query(SELECT + "WHERE p.id = ?", EnrollmentDao::map, id);
    }

    /**
     * true jika pendaftaran ini sudah punya nilai, presensi, atau tagihan. Tagihan pendaftaran yang belum
     * dibayar hanya dihitung jika includeUnpaidFee true.
     */
    public boolean hasHistory(int id, boolean includeUnpaidFee) throws SQLException {
        return query("""
                SELECT EXISTS (SELECT 1 FROM nilai WHERE pendaftaran_id = ?)
                    OR EXISTS (SELECT 1 FROM tagihan t WHERE t.pendaftaran_id = ?
                               AND (? OR t.jenis = 'spp'
                                    OR EXISTS (SELECT 1 FROM pembayaran b WHERE b.tagihan_id = t.id)))
                    OR EXISTS (SELECT 1 FROM pendaftaran p
                               JOIN jadwal j ON j.kelas_id = p.kelas_id
                               JOIN pertemuan pt ON pt.jadwal_id = j.id
                               JOIN presensi pr ON pr.pertemuan_id = pt.id AND pr.murid_id = p.murid_id
                               WHERE p.id = ? AND pt.tanggal >= p.tgl_mulai
                                 AND (p.tgl_selesai IS NULL OR pt.tanggal <= p.tgl_selesai))
                """, row -> row.getBoolean(1), id, id, includeUnpaidFee, id).getFirst();
    }

    /**
     * true jika dengan rentang tanggal baru ada presensi yang jadi di luar pendaftaran ini, atau nilai yang
     * bertanggal sebelum murid mulai.
     */
    public boolean recordsOutside(int id, LocalDate newStart, LocalDate newEnd) throws SQLException {
        return query("""
                SELECT EXISTS (SELECT 1 FROM nilai WHERE pendaftaran_id = ? AND tanggal < ?)
                    OR EXISTS (SELECT 1 FROM pendaftaran p
                               JOIN jadwal j ON j.kelas_id = p.kelas_id
                               JOIN pertemuan pt ON pt.jadwal_id = j.id
                               JOIN presensi pr ON pr.pertemuan_id = pt.id AND pr.murid_id = p.murid_id
                               WHERE p.id = ? AND pt.tanggal >= p.tgl_mulai
                                 AND (p.tgl_selesai IS NULL OR pt.tanggal <= p.tgl_selesai)
                                 AND (pt.tanggal < ? OR pt.tanggal > CAST(? AS date)))
                """, row -> row.getBoolean(1), id, newStart, id, newStart, newEnd).getFirst();
    }

    /** true jika murid punya presensi di kelas ini selama rentang pendaftaran tersebut. */
    public boolean hasAttendance(int id) throws SQLException {
        return query("""
                SELECT EXISTS (SELECT 1 FROM pendaftaran p
                               JOIN jadwal j ON j.kelas_id = p.kelas_id
                               JOIN pertemuan pt ON pt.jadwal_id = j.id
                               JOIN presensi pr ON pr.pertemuan_id = pt.id AND pr.murid_id = p.murid_id
                               WHERE p.id = ? AND pt.tanggal >= p.tgl_mulai
                                 AND (p.tgl_selesai IS NULL OR pt.tanggal <= p.tgl_selesai))
                """, row -> row.getBoolean(1), id).getFirst();
    }

    /**
     * Menyimpan pendaftaran baru. Jika ini pendaftaran pertama murid, tagihan biaya pendaftaran ikut dibuat
     * dalam pernyataan yang sama (jatuh tempo pada tanggal mulai).
     */
    public void insert(Enrollment e, BigDecimal registrationFee) throws SQLException {
        execute("""
                WITH baru AS (
                    INSERT INTO pendaftaran (murid_id, kelas_id, tgl_mulai, tgl_selesai) VALUES (?, ?, ?, ?)
                    RETURNING id, murid_id, tgl_mulai)
                INSERT INTO tagihan (murid_id, pendaftaran_id, jenis, periode, jumlah, jatuh_tempo)
                SELECT b.murid_id, b.id, 'pendaftaran', NULL, ?, b.tgl_mulai FROM baru b
                WHERE NOT EXISTS (SELECT 1 FROM pendaftaran p WHERE p.murid_id = b.murid_id)
                  AND NOT EXISTS (SELECT 1 FROM tagihan t
                                  WHERE t.murid_id = b.murid_id AND t.jenis = 'pendaftaran')
                """, e.studentId(), e.courseId(), e.startDate(), e.endDate(), registrationFee);
    }

    public void update(Enrollment e) throws SQLException {
        execute("UPDATE pendaftaran SET murid_id = ?, kelas_id = ?, tgl_mulai = ?, tgl_selesai = ? WHERE id = ?",
                e.studentId(), e.courseId(), e.startDate(), e.endDate(), e.id());
    }

    /**
     * Biaya pendaftaran berlaku per murid: jika murid masih punya pendaftaran lain, tagihannya dipindahkan
     * ke sana. Jika tidak, tagihan yang belum dibayar ikut terhapus. Satu transaksi.
     */
    public void delete(int id) throws SQLException {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement move = connection.prepareStatement("""
                    UPDATE tagihan t SET pendaftaran_id = (
                        SELECT p.id FROM pendaftaran p WHERE p.murid_id = t.murid_id AND p.id <> t.pendaftaran_id
                        ORDER BY p.tgl_mulai, p.id LIMIT 1)
                    WHERE t.pendaftaran_id = ? AND t.jenis = 'pendaftaran' AND EXISTS (
                        SELECT 1 FROM pendaftaran p WHERE p.murid_id = t.murid_id AND p.id <> t.pendaftaran_id)
                    """);
                 PreparedStatement fee = connection.prepareStatement("""
                    DELETE FROM tagihan t WHERE t.pendaftaran_id = ? AND t.jenis = 'pendaftaran'
                      AND NOT EXISTS (SELECT 1 FROM pembayaran b WHERE b.tagihan_id = t.id)
                    """);
                 PreparedStatement enrollment = connection.prepareStatement(
                         "DELETE FROM pendaftaran WHERE id = ?")) {
                move.setInt(1, id);
                move.executeUpdate();
                fee.setInt(1, id);
                fee.executeUpdate();
                enrollment.setInt(1, id);
                enrollment.executeUpdate();
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    private static Enrollment map(ResultSet row) throws SQLException {
        return new Enrollment(row.getInt("id"), row.getInt("murid_id"), row.getString("murid"),
                row.getInt("kelas_id"), row.getString("kelas"),
                row.getObject("tgl_mulai", LocalDate.class), row.getObject("tgl_selesai", LocalDate.class));
    }
}
