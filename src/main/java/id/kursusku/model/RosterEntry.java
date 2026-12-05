package id.kursusku.model;

/** Murid pada daftar presensi. status null berarti belum dicatat. */
public record RosterEntry(int studentId, String studentName, String status) {
}
