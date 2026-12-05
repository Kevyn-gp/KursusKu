# KursusKu: Catatan Proyek

## Ringkasan
Aplikasi desktop untuk admin lembaga kursus: keuangan, murid, dan guru. Menggantikan rekap manual di buku atau Excel.

## Teknologi
- Java (LTS), JavaFX, Maven
- PostgreSQL lewat PostgreSQL JDBC
- Konfigurasi koneksi di `db.properties` (masuk `.gitignore`); sediakan `db.properties.example`

## Pengguna
Hanya Admin. Guru dan murid tidak login.

## Fitur
**Keuangan**
- Status SPP per murid: lunas, belum jatuh tempo, menunggak
- Biaya pendaftaran Rp50.000, SPP Rp150.000-300.000 per bulan, paket intensif/privat
- Pengeluaran, termasuk honor guru
- Laporan bulanan: omset, pengeluaran, laba (omset dikurangi pengeluaran)

**Murid**
- Daftar murid baru, atur kelas, presensi, nilai, status SPP
- Peringatan: absen 3 pertemuan berturut-turut di satu kelas
- Peringatan: tandai saat lewat jatuh tempo, peringatan keras jika menunggak lebih dari 2 bulan

**Guru**
- Data guru dan jadwal mingguan
- Tolak jadwal bentrok (guru, ruang, kelas)
- Honor = jumlah pertemuan yang dihadiri x tarif; guru pengganti yang hadir mendapat honornya

## Tabel
- `users` (id, nama, username unik, password_hash)
- `murid` (id, nama, kontak, tgl_daftar, aktif)
- `guru` (id, nama, kontak, tarif_per_pertemuan, aktif)
- `ruang` (id, nama)
- `kelas` (id, nama, tipe: reguler/intensif/privat, tarif_spp)
- `pendaftaran` (id, murid_id, kelas_id, tgl_mulai, tgl_selesai)
- `jadwal` (id, kelas_id, guru_id, ruang_id, hari, jam_mulai, jam_selesai)
- `pertemuan` (id, jadwal_id, tanggal, guru_id, guru_hadir, honor)
- `presensi` (id, pertemuan_id, murid_id, status: hadir/izin/sakit/alpa)
- `nilai` (id, pendaftaran_id, jenis, skor, tanggal)
- `tagihan` (id, murid_id, pendaftaran_id, jenis, periode, jumlah, jatuh_tempo)
- `pembayaran` (id, tagihan_id, tanggal, jumlah, metode)
- `pengeluaran` (id, kategori, tanggal, jumlah, keterangan, guru_id boleh kosong)

## Aturan Data
- Anti-bentrok dijaga di database: extension `btree_gist`, `CREATE TYPE timerange AS RANGE (subtype = time)`, lalu EXCLUDE constraint untuk guru_id, ruang_id, dan kelas_id per hari
- `jam_selesai` harus lebih besar dari `jam_mulai`
- `pertemuan.honor` menyimpan tarif saat itu, agar laporan lama tidak berubah
- Status tagihan dihitung dari total pembayaran, tidak disimpan ganda
- Tagihan SPP tidak boleh dobel untuk pendaftaran dan periode yang sama
- Presensi unik per pertemuan dan murid
- Uang memakai NUMERIC / BigDecimal

## Aturan Kode
- Struktur: `model/`, `dao/`, `service/`, `controller/`, `util/`, FXML di `resources/`
- Semua query memakai `PreparedStatement`
- Password di-hash (BCrypt)
- Skema di `sql/schema.sql`, data contoh di `sql/seed.sql`
- Nama kode bahasa Inggris (nama tabel tetap seperti di atas), teks UI bahasa Indonesia

## Cara Kerja
- Kerjakan satu tahap sampai bisa dijalankan sebelum lanjut
- Setelah tiap tahap, perbarui `README.md`: cara menjalankan, progres, langkah berikutnya
- Tanyakan dulu jika ada keputusan besar yang belum tertulis
