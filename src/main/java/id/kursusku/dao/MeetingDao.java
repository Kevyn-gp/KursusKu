package id.kursusku.dao;

import id.kursusku.model.AttendanceRecord;
import id.kursusku.model.Meeting;
import id.kursusku.model.RosterEntry;
import id.kursusku.util.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public class MeetingDao extends BaseDao {

    private static final String SELECT = """
            SELECT pt.id, pt.jadwal_id, pt.tanggal, pt.guru_id, pt.guru_hadir, pt.honor,
                   k.nama AS kelas, g.nama AS guru, j.jam_mulai, pt.guru_id <> j.guru_id AS pengganti
            FROM pertemuan pt
            JOIN jadwal j ON j.id = pt.jadwal_id
            JOIN kelas k ON k.id = j.kelas_id
            JOIN guru g ON g.id = pt.guru_id
            """;

    private final Database database;

    public MeetingDao(Database database) {
        super(database);
        this.database = database;
    }

    public List<Meeting> findAll() throws SQLException {
        return query(SELECT + "ORDER BY pt.tanggal DESC, j.jam_mulai DESC", MeetingDao::map);
    }

    public List<Meeting> findById(int id) throws SQLException {
        return query(SELECT + "WHERE pt.id = ?", MeetingDao::map, id);
    }

    /**
     * Murid aktif yang terdaftar di kelas jadwal itu pada tanggal tersebut, ditambah murid yang sudah
     * punya presensi di pertemuan meetingId (0 untuk pertemuan baru).
     */
    public List<RosterEntry> roster(int scheduleId, LocalDate date, int meetingId) throws SQLException {
        return query("""
                SELECT m.id, m.nama, pr.status
                FROM murid m
                LEFT JOIN presensi pr ON pr.murid_id = m.id AND pr.pertemuan_id = ?
                WHERE pr.id IS NOT NULL
                   OR (m.aktif AND EXISTS (
                        SELECT 1 FROM pendaftaran p JOIN jadwal j ON j.kelas_id = p.kelas_id
                        WHERE j.id = ? AND p.murid_id = m.id AND p.tgl_mulai <= ?
                          AND (p.tgl_selesai IS NULL OR p.tgl_selesai >= ?)))
                ORDER BY m.nama, m.id
                """, row -> new RosterEntry(row.getInt("id"), row.getString("nama"), row.getString("status")),
                meetingId, scheduleId, date, date);
    }

    /** true jika guru sudah tercatat hadir di jadwal lain yang jamnya beririsan pada tanggal itu. */
    public boolean teacherBusy(int teacherId, LocalDate date, int scheduleId, int meetingId) throws SQLException {
        return query("""
                SELECT EXISTS (
                    SELECT 1 FROM pertemuan pt
                    JOIN jadwal j ON j.id = pt.jadwal_id
                    JOIN jadwal baru ON baru.id = ?
                    WHERE pt.guru_id = ? AND pt.guru_hadir AND pt.tanggal = ? AND pt.id <> ?
                      AND pt.jadwal_id <> baru.id
                      AND j.jam_mulai < baru.jam_selesai AND j.jam_selesai > baru.jam_mulai)
                """, row -> row.getBoolean(1), scheduleId, teacherId, date, meetingId).getFirst();
    }

    public boolean hasAttendance(int meetingId) throws SQLException {
        return query("SELECT EXISTS (SELECT 1 FROM presensi WHERE pertemuan_id = ?)",
                row -> row.getBoolean(1), meetingId).getFirst();
    }

    /** Menyimpan pertemuan dan seluruh presensinya dalam satu transaksi. */
    public void save(Meeting meeting, Map<Integer, String> attendance) throws SQLException {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int id = meeting.id() == null ? insert(connection, meeting) : update(connection, meeting);
                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM presensi WHERE pertemuan_id = ?")) {
                    delete.setInt(1, id);
                    delete.executeUpdate();
                }
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO presensi (pertemuan_id, murid_id, status) VALUES (?, ?, ?)")) {
                    for (Map.Entry<Integer, String> entry : attendance.entrySet()) {
                        insert.setInt(1, id);
                        insert.setInt(2, entry.getKey());
                        insert.setString(3, entry.getValue());
                        insert.addBatch();
                    }
                    insert.executeBatch();
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    public void delete(int id) throws SQLException {
        execute("DELETE FROM pertemuan WHERE id = ?", id);
    }

    /** Presensi murid aktif pada kelas yang pendaftarannya masih berjalan pada tanggal today. */
    public List<AttendanceRecord> activeAttendance(LocalDate today) throws SQLException {
        return query("""
                SELECT m.id AS murid_id, m.nama AS murid, k.id AS kelas_id, k.nama AS kelas, pt.tanggal, pr.status
                FROM presensi pr
                JOIN pertemuan pt ON pt.id = pr.pertemuan_id
                JOIN jadwal j ON j.id = pt.jadwal_id
                JOIN kelas k ON k.id = j.kelas_id
                JOIN murid m ON m.id = pr.murid_id
                WHERE m.aktif AND EXISTS (
                    SELECT 1 FROM pendaftaran p
                    WHERE p.murid_id = m.id AND p.kelas_id = k.id AND p.tgl_mulai <= pt.tanggal
                      AND (p.tgl_selesai IS NULL OR p.tgl_selesai >= ?))
                ORDER BY m.nama, m.id, k.nama, k.id, pt.tanggal, j.jam_mulai
                """, row -> new AttendanceRecord(row.getInt("murid_id"), row.getString("murid"),
                row.getInt("kelas_id"), row.getString("kelas"),
                row.getObject("tanggal", LocalDate.class), row.getString("status")), today);
    }

    private static int insert(Connection connection, Meeting m) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO pertemuan (jadwal_id, tanggal, guru_id, guru_hadir, honor) "
                        + "VALUES (?, ?, ?, ?, ?) RETURNING id")) {
            bind(statement, m);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    private static int update(Connection connection, Meeting m) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE pertemuan SET jadwal_id = ?, tanggal = ?, guru_id = ?, guru_hadir = ?, honor = ? "
                        + "WHERE id = ?")) {
            bind(statement, m);
            statement.setInt(6, m.id());
            statement.executeUpdate();
            return m.id();
        }
    }

    private static void bind(PreparedStatement statement, Meeting m) throws SQLException {
        statement.setInt(1, m.scheduleId());
        statement.setObject(2, m.date());
        statement.setInt(3, m.teacherId());
        statement.setBoolean(4, m.teacherPresent());
        statement.setBigDecimal(5, m.honor());
    }

    private static Meeting map(ResultSet row) throws SQLException {
        return new Meeting(row.getInt("id"), row.getInt("jadwal_id"), row.getObject("tanggal", LocalDate.class),
                row.getInt("guru_id"), row.getBoolean("guru_hadir"), row.getBigDecimal("honor"),
                row.getString("kelas"), row.getString("guru"), row.getObject("jam_mulai", LocalTime.class),
                row.getBoolean("pengganti"));
    }
}
