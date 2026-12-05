package id.kursusku.dao;

import id.kursusku.model.Grade;
import id.kursusku.util.Database;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class GradeDao extends BaseDao {

    public GradeDao(Database database) {
        super(database);
    }

    public List<Grade> findAll() throws SQLException {
        return query("""
                SELECT n.id, n.pendaftaran_id, m.nama AS murid, k.nama AS kelas, n.jenis, n.skor, n.tanggal
                FROM nilai n
                JOIN pendaftaran p ON p.id = n.pendaftaran_id
                JOIN murid m ON m.id = p.murid_id
                JOIN kelas k ON k.id = p.kelas_id
                ORDER BY n.tanggal DESC, m.nama, n.id
                """, row -> new Grade(row.getInt("id"), row.getInt("pendaftaran_id"), row.getString("murid"),
                row.getString("kelas"), row.getString("jenis"), row.getBigDecimal("skor"),
                row.getObject("tanggal", LocalDate.class)));
    }

    public void insert(Grade g) throws SQLException {
        execute("INSERT INTO nilai (pendaftaran_id, jenis, skor, tanggal) VALUES (?, ?, ?, ?)",
                g.enrollmentId(), g.kind(), g.score(), g.date());
    }

    public void update(Grade g) throws SQLException {
        execute("UPDATE nilai SET pendaftaran_id = ?, jenis = ?, skor = ?, tanggal = ? WHERE id = ?",
                g.enrollmentId(), g.kind(), g.score(), g.date(), g.id());
    }

    public void delete(int id) throws SQLException {
        execute("DELETE FROM nilai WHERE id = ?", id);
    }
}
