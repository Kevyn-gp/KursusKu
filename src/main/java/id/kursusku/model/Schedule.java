package id.kursusku.model;

import java.time.LocalTime;

/** Satu baris tabel jadwal. day: 1 = Senin ... 7 = Minggu. Nama hanya untuk ditampilkan. */
public record Schedule(Integer id, int courseId, String courseName, int teacherId, String teacherName,
                       int roomId, String roomName, int day, LocalTime start, LocalTime end) {
}
