package id.kursusku.service;

import id.kursusku.dao.StudentDao;
import id.kursusku.model.Student;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.sql.SQLException;
import java.util.List;

public class StudentService {

    private final StudentDao dao;

    public StudentService(StudentDao dao) {
        this.dao = dao;
    }

    public List<Student> findAll() throws SQLException {
        return dao.findAll();
    }

    public void save(Student input) throws SQLException, ValidationException {
        Student student = new Student(input.id(),
                Validator.required(input.name(), "Nama murid", 100),
                Validator.contact(input.contact()),
                Validator.chosen(input.registeredOn(), "Tanggal daftar"),
                input.active());
        if (student.id() == null) {
            dao.insert(student);
        } else {
            dao.update(student);
        }
    }

    public void delete(int id) throws SQLException {
        dao.delete(id);
    }
}
