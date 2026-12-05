package id.kursusku.service;

import id.kursusku.dao.EnrollmentDao;
import id.kursusku.dao.GradeDao;
import id.kursusku.model.Enrollment;
import id.kursusku.model.Grade;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class GradeService {

    private static final BigDecimal MAX_SCORE = BigDecimal.valueOf(100);

    private final GradeDao dao;
    private final EnrollmentDao enrollmentDao;

    public GradeService(GradeDao dao, EnrollmentDao enrollmentDao) {
        this.dao = dao;
        this.enrollmentDao = enrollmentDao;
    }

    public List<Grade> findAll() throws SQLException {
        return dao.findAll();
    }

    public void save(Grade input) throws SQLException, ValidationException {
        Grade grade = new Grade(input.id(), input.enrollmentId(), input.studentName(), input.courseName(),
                Validator.required(input.kind(), "Jenis nilai", 50),
                Validator.chosen(input.score(), "Skor"),
                Validator.chosen(input.date(), "Tanggal nilai"));
        if (grade.score().signum() < 0 || grade.score().compareTo(MAX_SCORE) > 0) {
            throw new ValidationException("Skor harus antara 0 dan 100.");
        }
        Enrollment enrollment = enrollmentDao.findById(grade.enrollmentId()).stream().findFirst()
                .orElseThrow(() -> new ValidationException("Pendaftaran wajib dipilih."));
        if (grade.date().isAfter(LocalDate.now())) {
            throw new ValidationException("Tanggal nilai tidak boleh di masa depan.");
        }
        if (grade.date().isBefore(enrollment.startDate())) {
            throw new ValidationException("Tanggal nilai tidak boleh sebelum murid mulai di kelas ini ("
                    + Formats.date(enrollment.startDate()) + ").");
        }
        if (grade.id() == null) {
            dao.insert(grade);
        } else {
            dao.update(grade);
        }
    }

    public void delete(int id) throws SQLException {
        dao.delete(id);
    }
}
