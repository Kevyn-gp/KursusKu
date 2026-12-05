package id.kursusku.dao;

import id.kursusku.model.Student;
import id.kursusku.util.Database;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class StudentDao extends BaseDao {

    public StudentDao(Database database) {
        super(database);
    }

    public List<Student> findAll() throws SQLException {
        return query("SELECT id, nama, kontak, tgl_daftar, aktif FROM murid ORDER BY aktif DESC, nama, id",
                row -> new Student(row.getInt("id"), row.getString("nama"), row.getString("kontak"),
                        row.getObject("tgl_daftar", LocalDate.class), row.getBoolean("aktif")));
    }

    public void insert(Student s) throws SQLException {
        execute("INSERT INTO murid (nama, kontak, tgl_daftar, aktif) VALUES (?, ?, ?, ?)",
                s.name(), s.contact(), s.registeredOn(), s.active());
    }

    public void update(Student s) throws SQLException {
        execute("UPDATE murid SET nama = ?, kontak = ?, tgl_daftar = ?, aktif = ? WHERE id = ?",
                s.name(), s.contact(), s.registeredOn(), s.active(), s.id());
    }

    public void delete(int id) throws SQLException {
        execute("DELETE FROM murid WHERE id = ?", id);
    }
}
