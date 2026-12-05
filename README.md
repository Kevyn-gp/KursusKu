# KursusKu

Aplikasi desktop untuk admin lembaga kursus: keuangan, murid, dan guru.
Dibuat dengan Java 25, JavaFX, Maven, dan PostgreSQL. Rincian kebutuhan ada di [catatan.md](catatan.md).

## Menjalankan di laptop baru, dari nol

Panduan ini untuk Windows. Perlu internet saat instalasi dan saat aplikasi pertama kali dijalankan.

### 1. Pasang perangkat

| Perangkat | Versi | Catatan saat memasang |
|---|---|---|
| JDK | 25 (LTS) | Misalnya Eclipse Temurin. Aktifkan pilihan **Set JAVA_HOME** dan **Add to PATH** |
| PostgreSQL | 18 (versi yang diuji) | Ingat password user `postgres`, biarkan port `5432`. `btree_gist` sudah termasuk |

**Maven tidak perlu dipasang.** Proyek memakai Maven Wrapper (`mvnw.cmd`), yang mengunduh Maven 3.9.11
dan semua dependensi secara otomatis saat pertama dijalankan.
Di Linux atau macOS gunakan `./mvnw` (jika ditolak, `sh mvnw`).

Tambahkan `C:\Program Files\PostgreSQL\18\bin` ke variabel lingkungan `Path`, lalu **buka PowerShell baru**
dan periksa:

```powershell
java -version
```

```powershell
psql --version
```

### 2. Salin proyek

Salin folder proyek ke laptop itu. Folder `target/` tidak perlu dibawa. `db.properties` jangan dibagikan karena
berisi password Anda. Semua perintah berikutnya dijalankan dari folder proyek di PowerShell.

### 3. Membuat database

`createdb` dan `psql` akan meminta password user `postgres`.

```powershell
createdb -U postgres kursusku
```

Lalu pilih **satu** dari tiga cara mengisinya:

**A. Dengan data contoh** (untuk mencoba):

```powershell
psql -U postgres -d kursusku -v ON_ERROR_STOP=1 -f sql/schema.sql
```

```powershell
psql -U postgres -d kursusku -v ON_ERROR_STOP=1 -f sql/seed.sql
```

**B. Kosong** (untuk dipakai sungguhan): jalankan `sql/schema.sql` saja (perintah pertama di cara A), buka
`psql -U postgres -d kursusku`, lalu buat akun admin (ganti `password_baru`):

```sql
CREATE EXTENSION IF NOT EXISTS pgcrypto;
INSERT INTO users (nama, username, password_hash)
VALUES ('Administrator', 'admin', crypt('password_baru', gen_salt('bf', 12)));
```

**C. Memindahkan data dari laptop lain:** jangan jalankan file SQL apa pun, lihat
[Backup dan memulihkan data](#backup-dan-memulihkan-data).

Untuk mengulang dari awal (**semua data terhapus**), jalankan `dropdb -U postgres kursusku`, lalu ulangi langkah ini.

### 4. Atur koneksi

```powershell
Copy-Item db.properties.example db.properties
```

Buka `db.properties` dan isi `db.password` sesuai password PostgreSQL di laptop itu.
File ini masuk `.gitignore`, jadi tidak ikut tersimpan di Git.

### 5. Jalankan aplikasi

Jalankan dari folder proyek (aplikasi mencari `db.properties` di folder tempat perintah dijalankan):

```powershell
.\mvnw.cmd javafx:run
```

Login data contoh: username `admin`, password `admin123`.

Password contoh ini sebaiknya diganti sebelum dipakai sungguhan. Belum ada menu ganti password, jadi
gunakan `psql -U postgres -d kursusku`, lalu (ganti `password_baru`):

```sql
CREATE EXTENSION IF NOT EXISTS pgcrypto;
UPDATE users SET password_hash = crypt('password_baru', gen_salt('bf', 12)) WHERE username = 'admin';
```

### Jika bermasalah

| Gejala | Penyebab dan solusi |
|---|---|
| `psql` / `createdb` tidak dikenali | Folder `bin` PostgreSQL belum ada di `Path`, atau PowerShell belum dibuka ulang |
| `JAVA_HOME` tidak ditemukan, atau `release version 25 not supported` | JDK 25 belum terpasang, atau `JAVA_HOME` menunjuk versi lama |
| Build pertama gagal mengunduh | Periksa internet, lalu jalankan lagi |
| "File db.properties tidak ditemukan" | Langkah 4 belum dilakukan, atau perintah dijalankan di luar folder proyek |
| "Tidak bisa terhubung ke database" | Layanan PostgreSQL mati, atau password/port di `db.properties` salah |
| "Database belum dibuat" / "Tabel belum dibuat" | Ulangi langkah 3 |

## Backup dan memulihkan data

Data tersimpan di PostgreSQL, **bukan** di folder proyek. Menyalin folder saja tidak membawa data.

### Membuat backup

```powershell
New-Item -ItemType Directory -Force backup
```

```powershell
pg_dump -U postgres -d kursusku -Fc -f "backup\kursusku_$(Get-Date -Format yyyy-MM-dd).dump"
```

Lakukan rutin (misalnya tiap minggu dan setelah menerima banyak pembayaran), lalu simpan salinannya di
tempat lain. File backup berisi data pribadi murid, jadi jangan dibagikan sembarangan. Folder `backup/`
tidak ikut tersimpan di Git.

### Memulihkan

Ke database kosong yang baru dibuat (ganti tanggal pada nama file):

```powershell
createdb -U postgres kursusku
```

```powershell
pg_restore -U postgres -d kursusku --no-owner --exit-on-error "backup\kursusku_2026-12-05.dump"
```

Jika database `kursusku` sudah ada, pulihkan dulu ke nama lain (misalnya `kursusku_pulih`) dan arahkan `db.url`
ke sana. Dengan begitu data lama tidak tertimpa.

Backup berbentuk teks `.sql` dipulihkan ke database kosong dengan
`psql -U postgres -d kursusku -v ON_ERROR_STOP=1 -f nama_file.sql`.

### Database yang dibuat sebelum tahap 4

Jalankan sekali (data tetap ada; aman jika terulang). Ini juga berlaku setelah memulihkan backup lama.

```powershell
psql -U postgres -d kursusku -v ON_ERROR_STOP=1 -f sql/upgrade_tahap4.sql
```

Jika gagal karena ada murid dengan dua tagihan pendaftaran, tidak ada yang berubah; hapus tagihan yang dobel dulu.

## Cara memakai

**Dashboard** menampilkan omset, pengeluaran, dan laba atau rugi bulan ini, jumlah murid aktif, pertemuan bulan
ini, total tunggakan, serta semua peringatan: tunggakan (merah jika lebih dari 2 bulan), absen 3 kali
berturut-turut, tagihan SPP bulan ini yang belum dibuat, dan honor yang belum dibayar atau lebih bayar.
Klik kartu atau peringatan untuk membuka halamannya. Isinya diperbarui setiap Dashboard dibuka.

| Menu | Isi |
|---|---|
| Murid | Nama, kontak (boleh kosong), tanggal daftar, status aktif |
| Guru | Nama, kontak, tarif per pertemuan, status aktif |
| Ruang | Nama ruang |
| Kelas | Nama, tipe (reguler/intensif/privat), SPP per bulan |
| Pendaftaran | Murid, kelas, tanggal mulai, tanggal selesai (boleh kosong) |
| Jadwal | Kelas, guru, ruang, hari, jam mulai dan selesai |
| Presensi | Pertemuan, guru bertugas, kehadiran guru, honor, dan presensi murid |
| Nilai | Jenis nilai, skor 0-100, tanggal, per murid dan kelas |
| Keuangan | Tab Tagihan, Tunggakan, Pengeluaran, dan Laporan |

Urutan pengisian untuk data baru: Ruang, Guru, Kelas, Murid, lalu Pendaftaran dan Jadwal.

- **Menambah:** isi form di kanan, klik **Tambah**. **Mengubah:** klik baris di tabel, ubah, klik **Simpan perubahan**.
- **Format:** tanggal `05/12/2026`, jam `14.00` atau `14:00`, uang `150000` atau `150.000`.
- Data yang masih dipakai (misalnya guru yang punya jadwal) tidak bisa dihapus. Nonaktifkan saja muridnya atau gurunya.
- Murid nonaktif tidak bisa didaftarkan, dan guru nonaktif tidak bisa diberi jadwal baru.
- Pendaftaran yang sudah punya presensi tidak bisa dihapus, dan tanggalnya tidak bisa diubah sampai presensi
  atau nilainya berada di luar rentang. Jika murid berhenti, isi **Tanggal selesai**, lalu periksa apakah ada
  tagihan bulan berikutnya yang perlu dihapus.
- Biaya pendaftaran milik murid: jika pendaftaran yang membawanya dihapus dan murid masih punya kelas lain,
  tagihannya dipindahkan ke kelas itu.
- Jadwal bentrok ditolak dengan menyebut guru, ruang, atau kelas yang bertabrakan.
- Tombol **Tema gelap / Tema terang** mengganti tampilan abu terang dan abu gelap; pilihannya diingat.

### Mencatat pertemuan dan presensi

1. Buka **Presensi**, pilih jadwal. Guru dan tanggal terisi otomatis (tanggal terakhir yang jatuh pada hari jadwal).
2. Jika diganti, pilih guru pengganti di **Guru bertugas**. Jika tidak ada guru sama sekali, hilangkan centang
   **Guru hadir**: pertemuan dianggap batal, honor Rp0, dan presensi tidak dicatat.
3. Atur status tiap murid (awalnya `hadir`; pilih `-` jika tidak ingin dicatat), lalu klik **Tambah**.

Aturan:

- **Honor** adalah tarif guru yang hadir pada saat dicatat. Mengubah tarif guru tidak mengubah honor lama.
  Honor baru dihitung ulang hanya jika guru atau kehadirannya pada pertemuan itu diubah.
- Tanggal harus sesuai hari jadwal dan tidak boleh di masa depan. Kelas pengganti di hari lain belum didukung.
- Daftar murid mengikuti pendaftaran yang berlaku pada tanggal tersebut.
- Jadwal pada pertemuan yang sudah dicatat tidak bisa diganti; hapus lalu catat ulang.

### Peringatan absen

Muncul di Dashboard dan halaman Presensi jika murid **alpa 3 pertemuan berturut-turut di satu kelas**.

- Hanya `alpa` yang dihitung. `hadir`, `izin`, dan `sakit` memutus hitungan.
- Yang dihitung adalah rangkaian terbaru, jadi peringatan hilang setelah murid hadir lagi.
- Pertemuan batal atau yang statusnya `-` tidak ikut dihitung.
- Murid nonaktif dan pendaftaran yang sudah selesai tidak diperingatkan.

## Keuangan

### Tagihan

- **Biaya pendaftaran Rp50.000, sekali per murid.** Dibuat otomatis saat murid pertama kali didaftarkan,
  jatuh tempo pada tanggal mulai. Kelas tambahan tidak ditagih lagi.
- **SPP bulanan:** di tab **Tagihan**, isi periode (misalnya `12/2026`), klik **Buat tagihan**. Satu tagihan
  per pendaftaran yang berjalan pada bulan itu (murid aktif), paling jauh untuk bulan depan. Aman diklik
  berulang kali; tidak ada tagihan dobel.
- **Jatuh tempo** tanggal 10. Murid yang mulai setelah tanggal 10 diberi 7 hari sejak tanggal mulai.
- Mulai di tengah bulan tetap ditagih **penuh**. Jumlahnya bisa diubah selama belum ada pembayaran.
- Tagihan yang dihapus akan dibuat lagi jika tagihan periode yang sama dibuat ulang.

### Pembayaran

- Klik baris tagihan, isi jumlah, tanggal, dan metode (tunai/transfer/lainnya), klik **Catat pembayaran**.
- Boleh dicicil. Pembayaran melebihi sisa tagihan atau bertanggal di masa depan ditolak.
- Salah catat: hapus pembayarannya di rincian tagihan. Tagihan yang sudah ada pembayarannya tidak bisa dihapus.
- Status dihitung dari pembayaran: **Lunas**, **Belum jatuh tempo** (sampai dengan tanggal jatuh tempo),
  atau **Menunggak** (lewat jatuh tempo dan belum lunas). Status SPP juga tampil di halaman Murid.

### Tunggakan

Tab **Tunggakan** dan Dashboard menampilkan murid yang menunggak. **Peringatan keras** (merah) muncul jika
tunggakan terlama sudah lewat lebih dari 2 bulan.

### Pengeluaran dan honor

- Kategori: Honor guru, Listrik, Sewa, Perlengkapan, Lainnya, atau ketik sendiri.
- Untuk **Honor guru**, pilih gurunya. Form menampilkan honor dari pertemuan, yang sudah dibayar, dan sisanya.
  Pembayaran tidak boleh melebihi sisa honor.
- Tanggal pengeluaran tidak boleh di masa depan.

### Laporan bulanan

- **Omset** = uang yang diterima (pembayaran bertanggal di bulan itu), termasuk pelunasan tunggakan lama.
- **Pengeluaran** = semua pengeluaran bertanggal di bulan itu, termasuk honor yang dibayarkan.
- **Laba** = omset - pengeluaran (tampil sebagai **Rugi** jika negatif).

## Menjalankan tes

```powershell
.\mvnw.cmd test
```

Perintah di atas melewati tes database (bentrok jadwal, honor, presensi, peringatan, nilai, keuangan, dashboard, CRUD).
Untuk menjalankannya, buat database khusus tes sekali saja:

```powershell
createdb -U postgres kursusku_test
```

Lalu (ganti `password_anda`):

```powershell
.\mvnw.cmd test "-Dtest.db.url=jdbc:postgresql://localhost:5432/kursusku_test" "-Dtest.db.password=password_anda"
```

**Seluruh isi database tes dihapus setiap kali tes berjalan.** Karena itu namanya wajib berakhiran `_test`.

## Struktur

```
sql/                     schema.sql, seed.sql, upgrade_tahap4.sql
src/main/java/id/kursusku/
  App.java               titik masuk aplikasi
  model/                 data
  dao/                   query database (PreparedStatement)
  service/               aturan bisnis
  controller/            pengendali halaman
  util/                  koneksi database, validasi, tema, animasi, navigasi
src/main/resources/      fxml/ dan css/
src/test/java/           tes
```

## Aturan yang dijaga database

- Jadwal bentrok (guru, ruang, atau kelas pada hari yang sama) ditolak. Jam yang bersambungan
  (misalnya 14.00-15.30 dan 15.30-17.00) diperbolehkan.
- `jam_selesai` harus lebih besar dari `jam_mulai`.
- Tagihan SPP unik per pendaftaran dan periode; tagihan biaya pendaftaran maksimal satu per murid.
- Presensi unik per pertemuan dan murid.
- Murid tidak bisa terdaftar ganda di kelas yang sama pada rentang tanggal yang beririsan.
- Honor hanya boleh lebih dari nol jika guru hadir.

Kolom `hari` pada `jadwal`: 1 = Senin sampai 7 = Minggu. Kolom `periode` pada `tagihan`: tanggal 1 bulan yang ditagih.

## Progres

- [x] Tahap 1, Fondasi: project Maven, skema dan data contoh, koneksi database, login, kerangka dashboard
- [x] Tahap 2, CRUD murid, guru, ruang, kelas, pendaftaran, dan jadwal; tema abu terang/gelap dan animasi
- [x] Tahap 3, Pertemuan, honor, presensi, nilai, dan peringatan absen
- [x] Tahap 4, Keuangan: tagihan, pembayaran, tunggakan, pengeluaran dan honor, laporan bulanan
- [x] Tahap 5, Dashboard ringkasan dan peringatan, perbaikan bug, panduan dari nol, dan backup

## Langkah berikutnya

Kelima tahap di [prompt.md](prompt.md) selesai. Hal yang belum ada, jika nanti dibutuhkan:

- Menu ganti password dan kelola akun admin (sekarang lewat `psql`).
- Kelas pengganti di hari selain hari jadwal.
- Batas tarif SPP: [catatan.md](catatan.md) menyebut Rp150.000-300.000, tetapi aplikasi menerima tarif lain.
- Tombol backup dari dalam aplikasi, cetak kuitansi, dan ekspor laporan.
- Paket installer, agar bisa dijalankan tanpa PowerShell.
