package id.kursusku.dao;

import id.kursusku.model.Schedule;
import id.kursusku.util.Database;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.List;

public class ScheduleDao extends BaseDao {

    private static final String SELECT = """
            SELECT j.id, j.kelas_id, k.nama AS kelas, j.guru_id, g.nama AS guru, j.ruang_id, r.nama AS ruang,
                   j.hari, j.jam_mulai, j.jam_selesai
            FROM jadwal j
            JOIN kelas k ON k.id = j.kelas_id
            JOIN guru g ON g.id = j.guru_id
            JOIN ruang r ON r.id = j.ruang_id
            """;

    public ScheduleDao(Database database) {
        super(database);
    }

    public List<Schedule> findAll() throws SQLException {
        return query(SELECT + "ORDER BY j.hari, j.jam_mulai, r.nama", ScheduleDao::map);
    }

    public List<Schedule> findById(int id) throws SQLException {
        return query(SELECT + "WHERE j.id = ?", ScheduleDao::map, id);
    }

    /**
     * Jadwal lain pada hari yang sama, jamnya beririsan, dan memakai guru, ruang, atau kelas yang sama.
     * Rentang [mulai, selesai): jam yang hanya bersambungan tidak ikut.
     */
    public List<Schedule> findConflicts(Schedule s) throws SQLException {
        return query(SELECT + """
                        WHERE j.hari = ? AND j.jam_mulai < ? AND j.jam_selesai > ?
                          AND (j.guru_id = ? OR j.ruang_id = ? OR j.kelas_id = ?)
                          AND j.id <> ?
                        ORDER BY j.jam_mulai
                        """, ScheduleDao::map,
                s.day(), s.end(), s.start(), s.teacherId(), s.roomId(), s.courseId(),
                s.id() == null ? 0 : s.id());
    }

    public boolean hasMeetings(int id) throws SQLException {
        return query("SELECT EXISTS (SELECT 1 FROM pertemuan WHERE jadwal_id = ?)",
                row -> row.getBoolean(1), id).getFirst();
    }

    public void insert(Schedule s) throws SQLException {
        execute("INSERT INTO jadwal (kelas_id, guru_id, ruang_id, hari, jam_mulai, jam_selesai) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                s.courseId(), s.teacherId(), s.roomId(), s.day(), s.start(), s.end());
    }

    public void update(Schedule s) throws SQLException {
        execute("UPDATE jadwal SET kelas_id = ?, guru_id = ?, ruang_id = ?, hari = ?, jam_mulai = ?, "
                        + "jam_selesai = ? WHERE id = ?",
                s.courseId(), s.teacherId(), s.roomId(), s.day(), s.start(), s.end(), s.id());
    }

    public void delete(int id) throws SQLException {
        execute("DELETE FROM jadwal WHERE id = ?", id);
    }

    private static Schedule map(ResultSet row) throws SQLException {
        return new Schedule(row.getInt("id"), row.getInt("kelas_id"), row.getString("kelas"),
                row.getInt("guru_id"), row.getString("guru"), row.getInt("ruang_id"), row.getString("ruang"),
                row.getInt("hari"), row.getObject("jam_mulai", LocalTime.class),
                row.getObject("jam_selesai", LocalTime.class));
    }
}
