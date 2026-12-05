package id.kursusku.service;

import id.kursusku.dao.EnrollmentDao;
import id.kursusku.dao.StudentDao;
import id.kursusku.model.Enrollment;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.sql.SQLException;
import java.util.List;

public class EnrollmentService {

    private final EnrollmentDao dao;
    private final StudentDao studentDao;

    public EnrollmentService(EnrollmentDao dao, StudentDao studentDao) {
        this.dao = dao;
        this.studentDao = studentDao;
    }

    public List<Enrollment> findAll() throws SQLException {
        return dao.findAll();
    }

    public void save(Enrollment e) throws SQLException, ValidationException {
        Validator.chosen(e.startDate(), "Tanggal mulai");
        if (e.endDate() != null && e.endDate().isBefore(e.startDate())) {
            throw new ValidationException("Tanggal selesai tidak boleh sebelum tanggal mulai.");
        }
        Enrollment old = e.id() == null ? null : dao.findById(e.id()).stream().findFirst()
                .orElseThrow(() -> new ValidationException("Pendaftaran ini sudah dihapus."));
        boolean studentChanged = old == null || old.studentId() != e.studentId();
        if (studentChanged && studentDao.findAll().stream()
                .anyMatch(s -> s.id() == e.studentId() && !s.active())) {
            throw new ValidationException("Murid yang nonaktif tidak bisa didaftarkan. Aktifkan dulu muridnya.");
        }
        if (old != null && (studentChanged || old.courseId() != e.courseId())
                && dao.hasHistory(e.id(), studentChanged)) {
            throw new ValidationException("Pendaftaran ini sudah punya nilai, tagihan, atau presensi, jadi murid dan "
                    + "kelasnya tidak bisa diganti. Isi tanggal selesai lalu buat pendaftaran baru.");
        }
        if (old != null && !studentChanged && old.courseId() == e.courseId()
                && dao.recordsOutside(e.id(), e.startDate(), e.endDate())) {
            throw new ValidationException("Ada presensi atau nilai di luar rentang tanggal baru. "
                    + "Sesuaikan tanggalnya, atau koreksi dulu presensi dan nilainya.");
        }
        if (old == null) {
            dao.insert(e, BillService.REGISTRATION_FEE);
        } else {
            dao.update(e);
        }
    }

    public void delete(int id) throws SQLException, ValidationException {
        // Presensi tidak terikat langsung ke pendaftaran di database, jadi dijaga di sini.
        if (dao.hasAttendance(id)) {
            throw new ValidationException("Pendaftaran ini sudah punya presensi, jadi tidak bisa dihapus. "
                    + "Isi tanggal selesai jika murid berhenti.");
        }
        dao.delete(id);
    }
}
