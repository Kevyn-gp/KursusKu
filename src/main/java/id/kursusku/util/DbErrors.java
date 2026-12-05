package id.kursusku.util;

import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import java.sql.SQLException;

/** Menerjemahkan error database menjadi pesan yang mudah dipahami. */
public final class DbErrors {

    private DbErrors() {
    }

    public static String message(Throwable error) {
        if (error instanceof ValidationException) {
            return error.getMessage();
        }
        if (!(error instanceof SQLException sql)) {
            return "Terjadi kesalahan: " + error.getMessage();
        }
        return switch (constraintOf(sql)) {
            case "jadwal_bentrok_guru" -> "Jadwal bentrok: guru ini sudah mengajar pada jam tersebut.";
            case "jadwal_bentrok_ruang" -> "Jadwal bentrok: ruang ini sudah dipakai pada jam tersebut.";
            case "jadwal_bentrok_kelas" -> "Jadwal bentrok: kelas ini sudah punya jadwal pada jam tersebut.";
            case "jadwal_jam_valid" -> "Jam selesai harus lebih besar dari jam mulai.";
            case "pendaftaran_tidak_ganda" ->
                    "Murid ini sudah terdaftar di kelas tersebut pada periode yang beririsan.";
            case "pertemuan_unik" -> "Pertemuan untuk jadwal ini pada tanggal tersebut sudah dicatat.";
            case "tagihan_spp_unik" -> "Tagihan SPP untuk periode ini sudah ada.";
            case "tagihan_pendaftaran_per_murid" -> "Murid ini sudah punya tagihan pendaftaran.";
            case "ruang_nama_key" -> "Nama ruang sudah dipakai.";
            case "kelas_nama_key" -> "Nama kelas sudah dipakai.";
            default -> byState(sql);
        };
    }

    private static String byState(SQLException error) {
        String state = error.getSQLState();
        if ("23503".equals(state)) {
            return "Data ini masih dipakai data lain (misalnya jadwal, pendaftaran, atau tagihan), "
                    + "sehingga tidak bisa dihapus.";
        }
        if (state != null && (state.startsWith("08") || state.startsWith("28"))) {
            return "Tidak bisa terhubung ke database. Pastikan PostgreSQL berjalan dan db.properties benar.";
        }
        if ("3D000".equals(state)) {
            return "Database belum dibuat. Ikuti bagian \"Membuat database\" di README.md.";
        }
        if ("42P01".equals(state)) {
            return "Tabel belum dibuat. Jalankan sql/schema.sql pada database (lihat README.md).";
        }
        return "Kesalahan database: " + error.getMessage();
    }

    private static String constraintOf(SQLException error) {
        if (error instanceof PSQLException pg) {
            ServerErrorMessage server = pg.getServerErrorMessage();
            if (server != null && server.getConstraint() != null) {
                return server.getConstraint();
            }
        }
        return "";
    }
}
