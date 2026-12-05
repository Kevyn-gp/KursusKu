package id.kursusku.service;

import id.kursusku.dao.RoomDao;
import id.kursusku.model.Room;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.sql.SQLException;
import java.util.List;

public class RoomService {

    private final RoomDao dao;

    public RoomService(RoomDao dao) {
        this.dao = dao;
    }

    public List<Room> findAll() throws SQLException {
        return dao.findAll();
    }

    public void save(Room input) throws SQLException, ValidationException {
        Room room = new Room(input.id(), Validator.required(input.name(), "Nama ruang", 50));
        if (room.id() == null) {
            dao.insert(room);
        } else {
            dao.update(room);
        }
    }

    public void delete(int id) throws SQLException {
        dao.delete(id);
    }
}
