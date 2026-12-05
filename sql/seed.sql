-- Data contoh. Jalankan sekali setelah schema.sql pada database yang masih kosong:
--   psql -U postgres -d kursusku -v ON_ERROR_STOP=1 -f sql/seed.sql
-- ID ditulis berurutan mulai dari 1 (identity pada tabel kosong).

SET client_encoding = 'UTF8';

BEGIN;

-- Login contoh: admin / admin123
INSERT INTO users (nama, username, password_hash) VALUES
    ('Administrator', 'admin', '$2a$12$pq0CfXCt9zsMER/tj43wTu7gA.xg/vPmwJXhN9odQpQuAlmzPNNKu');

INSERT INTO murid (nama, kontak, tgl_daftar) VALUES
    ('Andi Pratama',  '081200000001', DATE '2026-09-01'),
    ('Bunga Lestari', '081200000002', DATE '2026-09-03'),
    ('Citra Dewi',    '081200000003', DATE '2026-10-01'),
    ('Dimas Saputra', '081200000004', DATE '2026-11-02'),
    ('Eka Wulandari', '081200000005', DATE '2026-11-05');

INSERT INTO guru (nama, kontak, tarif_per_pertemuan) VALUES
    ('Budi Santoso', '081300000001', 75000),
    ('Sari Rahayu',  '081300000002', 90000),
    ('Joko Widodo',  '081300000003', 80000);

INSERT INTO ruang (nama) VALUES ('Ruang A'), ('Ruang B'), ('Ruang C');

INSERT INTO kelas (nama, tipe, tarif_spp) VALUES
    ('Matematika SMP',  'reguler',  150000),
    ('Bahasa Inggris',  'intensif', 225000),
    ('Piano Privat',    'privat',   300000);

INSERT INTO pendaftaran (murid_id, kelas_id, tgl_mulai) VALUES
    (1, 1, DATE '2026-09-01'),
    (2, 1, DATE '2026-09-03'),
    (3, 2, DATE '2026-10-01'),
    (4, 1, DATE '2026-11-02'),
    (5, 3, DATE '2026-11-05');

-- Senin: dua jadwal bersambungan (14.00-15.30 lalu 15.30-17.00) di ruang yang sama.
INSERT INTO jadwal (kelas_id, guru_id, ruang_id, hari, jam_mulai, jam_selesai) VALUES
    (1, 1, 1, 1, TIME '14:00', TIME '15:30'),
    (2, 2, 1, 1, TIME '15:30', TIME '17:00'),
    (3, 3, 3, 4, TIME '16:00', TIME '17:00');

-- Pertemuan ke-4: Budi tidak hadir, digantikan Sari (honor memakai tarif Sari).
INSERT INTO pertemuan (jadwal_id, tanggal, guru_id, guru_hadir, honor) VALUES
    (1, DATE '2026-11-02', 1, TRUE,  75000),
    (1, DATE '2026-11-09', 1, TRUE,  75000),
    (1, DATE '2026-11-16', 1, TRUE,  75000),
    (1, DATE '2026-11-23', 2, TRUE,  90000),
    (2, DATE '2026-11-02', 2, TRUE,  90000),
    (3, DATE '2026-11-05', 3, TRUE,  80000),
    (3, DATE '2026-11-12', 3, FALSE, 0);

-- Murid 2 (Bunga) alpa tiga pertemuan berturut-turut.
INSERT INTO presensi (pertemuan_id, murid_id, status) VALUES
    (1, 1, 'hadir'), (1, 2, 'hadir'), (1, 4, 'hadir'),
    (2, 1, 'hadir'), (2, 2, 'alpa'),  (2, 4, 'izin'),
    (3, 1, 'sakit'), (3, 2, 'alpa'),  (3, 4, 'hadir'),
    (4, 1, 'hadir'), (4, 2, 'alpa'),  (4, 4, 'hadir'),
    (5, 3, 'hadir'),
    (6, 5, 'hadir');

INSERT INTO nilai (pendaftaran_id, jenis, skor, tanggal) VALUES
    (1, 'Kuis',  85, DATE '2026-11-09'),
    (2, 'Kuis',  70, DATE '2026-11-09'),
    (3, 'Ujian', 90, DATE '2026-11-30');

INSERT INTO tagihan (murid_id, pendaftaran_id, jenis, periode, jumlah, jatuh_tempo) VALUES
    (1, 1, 'pendaftaran', NULL,              50000,  DATE '2026-09-01'),  -- 1 lunas
    (1, 1, 'spp',         DATE '2026-11-01', 150000, DATE '2026-11-10'),  -- 2 lunas
    (1, 1, 'spp',         DATE '2026-12-01', 150000, DATE '2026-12-10'),  -- 3
    (2, 2, 'spp',         DATE '2026-09-01', 150000, DATE '2026-09-10'),  -- 4 tidak dibayar
    (2, 2, 'spp',         DATE '2026-10-01', 150000, DATE '2026-10-10'),  -- 5 tidak dibayar
    (3, 3, 'spp',         DATE '2026-11-01', 225000, DATE '2026-11-10'),  -- 6 dibayar sebagian
    (4, 4, 'pendaftaran', NULL,              50000,  DATE '2026-11-02'),  -- 7 lunas
    (5, 5, 'spp',         DATE '2026-12-01', 300000, DATE '2026-12-10');  -- 8

INSERT INTO pembayaran (tagihan_id, tanggal, jumlah, metode) VALUES
    (1, DATE '2026-09-01', 50000,  'tunai'),
    (2, DATE '2026-11-05', 150000, 'transfer'),
    (6, DATE '2026-11-08', 100000, 'tunai'),
    (7, DATE '2026-11-02', 50000,  'tunai');

INSERT INTO pengeluaran (kategori, tanggal, jumlah, keterangan, guru_id) VALUES
    ('Honor guru',  DATE '2026-11-30', 225000, 'Honor November', 1),
    ('Listrik',     DATE '2026-11-20', 350000, 'Tagihan listrik', NULL),
    ('Perlengkapan', DATE '2026-11-03', 120000, 'Spidol dan kertas', NULL);

COMMIT;
