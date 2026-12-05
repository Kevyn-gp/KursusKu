package id.kursusku.service;

import id.kursusku.dao.ScheduleDao;
import id.kursusku.dao.TeacherDao;
import id.kursusku.model.Schedule;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ScheduleService {

    private final ScheduleDao dao;
    private final TeacherDao teacherDao;

    public ScheduleService(ScheduleDao dao, TeacherDao teacherDao) {
        this.dao = dao;
        this.teacherDao = teacherDao;
    }

    public List<Schedule> findAll() throws SQLException {
        return dao.findAll();
    }

    /**
     * Menyimpan jadwal. Bentrok diperiksa lebih dulu agar pesannya rinci;
     * constraint di database tetap menjadi penjaga terakhir.
     */
    public void save(Schedule s) throws SQLException, ValidationException {
        Validator.chosen(s.start(), "Jam mulai");
        Validator.chosen(s.end(), "Jam selesai");
        if (s.day() < 1 || s.day() > 7) {
            throw new ValidationException("Hari wajib dipilih.");
        }
        if (!s.end().isAfter(s.start())) {
            throw new ValidationException("Jam selesai harus lebih besar dari jam mulai.");
        }
        Schedule old = s.id() == null ? null : dao.findById(s.id()).stream().findFirst()
                .orElseThrow(() -> new ValidationException("Jadwal ini sudah dihapus."));
        if ((old == null || old.teacherId() != s.teacherId()) && teacherDao.findAll().stream()
                .anyMatch(t -> t.id() == s.teacherId() && !t.active())) {
            throw new ValidationException("Guru yang nonaktif tidak bisa diberi jadwal.");
        }
        if (old != null && old.courseId() != s.courseId() && dao.hasMeetings(s.id())) {
            throw new ValidationException("Jadwal ini sudah punya catatan pertemuan, jadi kelasnya tidak bisa "
                    + "diganti. Buat jadwal baru.");
        }
        List<Schedule> conflicts = dao.findConflicts(s);
        if (!conflicts.isEmpty()) {
            throw new ValidationException(conflictMessage(s, conflicts));
        }
        if (old == null) {
            dao.insert(s);
        } else {
            dao.update(s);
        }
    }

    public void delete(int id) throws SQLException {
        dao.delete(id);
    }

    static String conflictMessage(Schedule wanted, List<Schedule> conflicts) {
        List<String> lines = new ArrayList<>();
        for (Schedule other : conflicts) {
            String time = Formats.time(other.start()) + "-" + Formats.time(other.end());
            if (other.teacherId() == wanted.teacherId()) {
                lines.add("• Guru " + other.teacherName() + " sudah mengajar " + other.courseName()
                        + " pukul " + time + ".");
            }
            if (other.roomId() == wanted.roomId()) {
                lines.add("• " + other.roomName() + " sudah dipakai kelas " + other.courseName()
                        + " pukul " + time + ".");
            }
            if (other.courseId() == wanted.courseId()) {
                lines.add("• Kelas " + other.courseName() + " sudah punya jadwal pukul " + time + ".");
            }
        }
        return "Jadwal bentrok pada hari " + Formats.day(wanted.day()) + ":\n" + String.join("\n", lines);
    }
}
