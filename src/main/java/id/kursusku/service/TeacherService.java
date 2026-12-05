package id.kursusku.service;

import id.kursusku.dao.TeacherDao;
import id.kursusku.model.Teacher;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.sql.SQLException;
import java.util.List;

public class TeacherService {

    private final TeacherDao dao;

    public TeacherService(TeacherDao dao) {
        this.dao = dao;
    }

    public List<Teacher> findAll() throws SQLException {
        return dao.findAll();
    }

    public void save(Teacher input) throws SQLException, ValidationException {
        Teacher teacher = new Teacher(input.id(),
                Validator.required(input.name(), "Nama guru", 100),
                Validator.contact(input.contact()),
                Validator.chosen(input.ratePerMeeting(), "Tarif per pertemuan"),
                input.active());
        if (teacher.ratePerMeeting().signum() < 0) {
            throw new ValidationException("Tarif per pertemuan tidak boleh negatif.");
        }
        if (teacher.id() == null) {
            dao.insert(teacher);
        } else {
            dao.update(teacher);
        }
    }

    public void delete(int id) throws SQLException {
        dao.delete(id);
    }
}
