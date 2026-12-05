package id.kursusku.dao;

import id.kursusku.model.Course;
import id.kursusku.util.Database;

import java.sql.SQLException;
import java.util.List;

public class CourseDao extends BaseDao {

    public CourseDao(Database database) {
        super(database);
    }

    public List<Course> findAll() throws SQLException {
        return query("SELECT id, nama, tipe, tarif_spp FROM kelas ORDER BY nama",
                row -> new Course(row.getInt("id"), row.getString("nama"), row.getString("tipe"),
                        row.getBigDecimal("tarif_spp")));
    }

    public void insert(Course c) throws SQLException {
        execute("INSERT INTO kelas (nama, tipe, tarif_spp) VALUES (?, ?, ?)",
                c.name(), c.type(), c.monthlyFee());
    }

    public void update(Course c) throws SQLException {
        execute("UPDATE kelas SET nama = ?, tipe = ?, tarif_spp = ? WHERE id = ?",
                c.name(), c.type(), c.monthlyFee(), c.id());
    }

    public void delete(int id) throws SQLException {
        execute("DELETE FROM kelas WHERE id = ?", id);
    }
}
