package id.kursusku.dao;

import id.kursusku.model.Room;
import id.kursusku.util.Database;

import java.sql.SQLException;
import java.util.List;

public class RoomDao extends BaseDao {

    public RoomDao(Database database) {
        super(database);
    }

    public List<Room> findAll() throws SQLException {
        return query("SELECT id, nama FROM ruang ORDER BY nama",
                row -> new Room(row.getInt("id"), row.getString("nama")));
    }

    public void insert(Room r) throws SQLException {
        execute("INSERT INTO ruang (nama) VALUES (?)", r.name());
    }

    public void update(Room r) throws SQLException {
        execute("UPDATE ruang SET nama = ? WHERE id = ?", r.name(), r.id());
    }

    public void delete(int id) throws SQLException {
        execute("DELETE FROM ruang WHERE id = ?", id);
    }
}
