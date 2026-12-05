package id.kursusku.dao;

import id.kursusku.model.Teacher;
import id.kursusku.util.Database;

import java.sql.SQLException;
import java.util.List;

public class TeacherDao extends BaseDao {

    public TeacherDao(Database database) {
        super(database);
    }

    public List<Teacher> findAll() throws SQLException {
        return query("SELECT id, nama, kontak, tarif_per_pertemuan, aktif FROM guru ORDER BY aktif DESC, nama, id",
                row -> new Teacher(row.getInt("id"), row.getString("nama"), row.getString("kontak"),
                        row.getBigDecimal("tarif_per_pertemuan"), row.getBoolean("aktif")));
    }

    public void insert(Teacher t) throws SQLException {
        execute("INSERT INTO guru (nama, kontak, tarif_per_pertemuan, aktif) VALUES (?, ?, ?, ?)",
                t.name(), t.contact(), t.ratePerMeeting(), t.active());
    }

    public void update(Teacher t) throws SQLException {
        execute("UPDATE guru SET nama = ?, kontak = ?, tarif_per_pertemuan = ?, aktif = ? WHERE id = ?",
                t.name(), t.contact(), t.ratePerMeeting(), t.active(), t.id());
    }

    public void delete(int id) throws SQLException {
        execute("DELETE FROM guru WHERE id = ?", id);
    }
}
