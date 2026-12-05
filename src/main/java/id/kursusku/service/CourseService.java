package id.kursusku.service;

import id.kursusku.dao.CourseDao;
import id.kursusku.model.Course;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.sql.SQLException;
import java.util.List;

public class CourseService {

    public static final List<String> TYPES = List.of("reguler", "intensif", "privat");

    private final CourseDao dao;

    public CourseService(CourseDao dao) {
        this.dao = dao;
    }

    public List<Course> findAll() throws SQLException {
        return dao.findAll();
    }

    public void save(Course input) throws SQLException, ValidationException {
        Course course = new Course(input.id(),
                Validator.required(input.name(), "Nama kelas", 100),
                Validator.chosen(input.type(), "Tipe kelas"),
                Validator.chosen(input.monthlyFee(), "Tarif SPP"));
        if (!TYPES.contains(course.type())) {
            throw new ValidationException("Tipe kelas harus reguler, intensif, atau privat.");
        }
        if (course.monthlyFee().signum() <= 0) {
            throw new ValidationException("Tarif SPP harus lebih dari 0.");
        }
        if (course.id() == null) {
            dao.insert(course);
        } else {
            dao.update(course);
        }
    }

    public void delete(int id) throws SQLException {
        dao.delete(id);
    }
}
