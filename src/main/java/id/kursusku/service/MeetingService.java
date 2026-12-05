package id.kursusku.service;

import id.kursusku.dao.MeetingDao;
import id.kursusku.dao.ScheduleDao;
import id.kursusku.dao.TeacherDao;
import id.kursusku.model.AbsenceWarning;
import id.kursusku.model.AttendanceRecord;
import id.kursusku.model.Meeting;
import id.kursusku.model.RosterEntry;
import id.kursusku.model.Schedule;
import id.kursusku.model.Teacher;
import id.kursusku.util.Formats;
import id.kursusku.util.ValidationException;
import id.kursusku.util.Validator;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class MeetingService {

    public static final List<String> STATUSES = List.of("hadir", "izin", "sakit", "alpa");

    /** Jumlah alpa berturut-turut di satu kelas yang memunculkan peringatan. */
    public static final int WARNING_STREAK = 3;

    private final MeetingDao dao;
    private final ScheduleDao scheduleDao;
    private final TeacherDao teacherDao;

    public MeetingService(MeetingDao dao, ScheduleDao scheduleDao, TeacherDao teacherDao) {
        this.dao = dao;
        this.scheduleDao = scheduleDao;
        this.teacherDao = teacherDao;
    }

    public List<Meeting> findAll() throws SQLException {
        return dao.findAll();
    }

    public List<RosterEntry> roster(int scheduleId, LocalDate date, Integer meetingId) throws SQLException {
        return dao.roster(scheduleId, date, meetingId == null ? 0 : meetingId);
    }

    /**
     * Mencatat pertemuan beserta presensinya. Honor ditentukan di sini: tarif guru yang hadir saat dicatat,
     * 0 jika tidak ada guru. Honor lama dipertahankan selama guru dan kehadirannya tidak berubah.
     *
     * @param attendance id murid ke status; murid yang tidak ada di map tidak dicatat
     */
    public void save(Integer meetingId, int scheduleId, LocalDate date, int teacherId, boolean teacherPresent,
                     Map<Integer, String> attendance) throws SQLException, ValidationException {
        Validator.chosen(date, "Tanggal pertemuan");
        Meeting old = meetingId == null ? null : dao.findById(meetingId).stream().findFirst()
                .orElseThrow(() -> new ValidationException("Pertemuan ini sudah dihapus."));
        Schedule schedule = scheduleDao.findById(scheduleId).stream().findFirst()
                .orElseThrow(() -> new ValidationException("Jadwal wajib dipilih."));
        if (old != null && old.scheduleId() != scheduleId) {
            throw new ValidationException("Jadwal pada pertemuan yang sudah dicatat tidak bisa diganti. "
                    + "Hapus pertemuan ini lalu catat ulang.");
        }
        if (date.isAfter(LocalDate.now())) {
            throw new ValidationException("Tanggal pertemuan tidak boleh di masa depan.");
        }
        if ((old == null || !old.date().equals(date)) && date.getDayOfWeek().getValue() != schedule.day()) {
            throw new ValidationException("Tanggal " + Formats.date(date) + " bukan hari "
                    + Formats.day(schedule.day()) + " sesuai jadwal.");
        }
        Teacher teacher = teacherDao.findAll().stream().filter(t -> t.id() == teacherId).findFirst()
                .orElseThrow(() -> new ValidationException("Guru wajib dipilih."));
        if (!teacher.active() && (old == null || old.teacherId() != teacherId)) {
            throw new ValidationException("Guru yang nonaktif tidak bisa bertugas.");
        }
        int id = meetingId == null ? 0 : meetingId;
        if (teacherPresent && dao.teacherBusy(teacherId, date, scheduleId, id)) {
            throw new ValidationException("Guru " + teacher.name()
                    + " sudah tercatat mengajar di kelas lain pada jam yang beririsan.");
        }
        if (!teacherPresent) {
            if (!attendance.isEmpty()) {
                throw new ValidationException("Tanpa guru, pertemuan dianggap batal dan presensi tidak dicatat.");
            }
            if (old != null && dao.hasAttendance(id)) {
                throw new ValidationException("Pertemuan ini sudah punya presensi. Jika memang batal, "
                        + "hapus pertemuan ini lalu catat ulang.");
            }
        }
        if (!STATUSES.containsAll(attendance.values())) {
            throw new ValidationException("Status presensi harus hadir, izin, sakit, atau alpa.");
        }
        Set<Integer> allowed = dao.roster(scheduleId, date, id).stream()
                .map(RosterEntry::studentId).collect(Collectors.toSet());
        if (!allowed.containsAll(attendance.keySet())) {
            throw new ValidationException("Ada murid yang tidak terdaftar di kelas ini pada tanggal tersebut.");
        }

        BigDecimal honor;
        if (!teacherPresent) {
            honor = BigDecimal.ZERO;
        } else if (old != null && old.teacherPresent() && old.teacherId() == teacherId) {
            honor = old.honor();
        } else {
            honor = teacher.ratePerMeeting();
        }
        dao.save(new Meeting(meetingId, scheduleId, date, teacherId, teacherPresent, honor,
                null, null, null, false), attendance);
    }

    public void delete(int id) throws SQLException {
        dao.delete(id);
    }

    public List<AbsenceWarning> absenceWarnings() throws SQLException {
        return findWarnings(dao.activeAttendance(LocalDate.now()));
    }

    public static String describe(AbsenceWarning w) {
        return w.studentName() + " alpa " + w.count() + " pertemuan berturut-turut di " + w.courseName()
                + " (sejak " + Formats.date(w.since()) + ")";
    }

    /**
     * Peringatan untuk rangkaian alpa yang sedang berjalan: dihitung dari catatan terakhir ke belakang.
     * Hadir, izin, atau sakit memutus rangkaian.
     *
     * @param records urut menaik menurut waktu di dalam tiap pasangan murid dan kelas
     */
    static List<AbsenceWarning> findWarnings(List<AttendanceRecord> records) {
        Map<List<Integer>, List<AttendanceRecord>> groups = records.stream().collect(Collectors.groupingBy(
                r -> List.of(r.studentId(), r.courseId()), LinkedHashMap::new, Collectors.toList()));
        List<AbsenceWarning> warnings = new ArrayList<>();
        for (List<AttendanceRecord> history : groups.values()) {
            int count = 0;
            while (count < history.size() && "alpa".equals(history.get(history.size() - 1 - count).status())) {
                count++;
            }
            if (count >= WARNING_STREAK) {
                AttendanceRecord first = history.get(history.size() - count);
                warnings.add(new AbsenceWarning(first.studentId(), first.studentName(), first.courseName(),
                        count, first.date()));
            }
        }
        return warnings;
    }
}
