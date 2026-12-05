-- Skema database KursusKu (PostgreSQL).
-- Jalankan sekali pada database kosong:
--   psql -U postgres -d kursusku -v ON_ERROR_STOP=1 -f sql/schema.sql

BEGIN;

CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TYPE timerange AS RANGE (subtype = time);

CREATE TABLE users (
    id            INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nama          VARCHAR(100) NOT NULL CHECK (btrim(nama) <> ''),
    username      VARCHAR(50)  NOT NULL UNIQUE CHECK (btrim(username) <> ''),
    password_hash VARCHAR(100) NOT NULL
);

CREATE TABLE murid (
    id         INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nama       VARCHAR(100) NOT NULL CHECK (btrim(nama) <> ''),
    kontak     VARCHAR(100),
    tgl_daftar DATE    NOT NULL DEFAULT CURRENT_DATE,
    aktif      BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE guru (
    id                  INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nama                VARCHAR(100)  NOT NULL CHECK (btrim(nama) <> ''),
    kontak              VARCHAR(100),
    tarif_per_pertemuan NUMERIC(12,2) NOT NULL CHECK (tarif_per_pertemuan >= 0),
    aktif               BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE ruang (
    id   INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nama VARCHAR(50) NOT NULL UNIQUE CHECK (btrim(nama) <> '')
);

CREATE TABLE kelas (
    id        INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nama      VARCHAR(100)  NOT NULL UNIQUE CHECK (btrim(nama) <> ''),
    tipe      VARCHAR(10)   NOT NULL CHECK (tipe IN ('reguler', 'intensif', 'privat')),
    tarif_spp NUMERIC(12,2) NOT NULL CHECK (tarif_spp > 0)
);

CREATE TABLE pendaftaran (
    id          INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    murid_id    INTEGER NOT NULL REFERENCES murid (id),
    kelas_id    INTEGER NOT NULL REFERENCES kelas (id),
    tgl_mulai   DATE    NOT NULL,
    tgl_selesai DATE,
    CONSTRAINT pendaftaran_tanggal_valid
        CHECK (tgl_selesai IS NULL OR tgl_selesai >= tgl_mulai),
    -- Seorang murid tidak boleh terdaftar ganda di kelas yang sama pada rentang tanggal yang beririsan.
    CONSTRAINT pendaftaran_tidak_ganda
        EXCLUDE USING gist (
            murid_id WITH =,
            kelas_id WITH =,
            daterange(tgl_mulai, tgl_selesai, '[]') WITH &&
        ),
    -- Dipakai foreign key gabungan di tabel tagihan.
    UNIQUE (id, murid_id)
);

-- hari: 1 = Senin ... 7 = Minggu.
-- Rentang jam bersifat [mulai, selesai), jadi jadwal yang bersambungan tidak dianggap bentrok.
CREATE TABLE jadwal (
    id          INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kelas_id    INTEGER  NOT NULL REFERENCES kelas (id),
    guru_id     INTEGER  NOT NULL REFERENCES guru (id),
    ruang_id    INTEGER  NOT NULL REFERENCES ruang (id),
    hari        SMALLINT NOT NULL CHECK (hari BETWEEN 1 AND 7),
    jam_mulai   TIME     NOT NULL,
    jam_selesai TIME     NOT NULL,
    CONSTRAINT jadwal_jam_valid CHECK (jam_selesai > jam_mulai),
    CONSTRAINT jadwal_bentrok_guru
        EXCLUDE USING gist (guru_id WITH =, hari WITH =, timerange(jam_mulai, jam_selesai) WITH &&),
    CONSTRAINT jadwal_bentrok_ruang
        EXCLUDE USING gist (ruang_id WITH =, hari WITH =, timerange(jam_mulai, jam_selesai) WITH &&),
    CONSTRAINT jadwal_bentrok_kelas
        EXCLUDE USING gist (kelas_id WITH =, hari WITH =, timerange(jam_mulai, jam_selesai) WITH &&)
);

-- guru_id adalah guru yang bertugas pada pertemuan itu (bisa guru pengganti).
-- honor menyimpan tarif saat pertemuan dicatat agar laporan lama tidak berubah.
CREATE TABLE pertemuan (
    id         INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    jadwal_id  INTEGER       NOT NULL REFERENCES jadwal (id),
    tanggal    DATE          NOT NULL,
    guru_id    INTEGER       NOT NULL REFERENCES guru (id),
    guru_hadir BOOLEAN       NOT NULL,
    honor      NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (honor >= 0),
    CONSTRAINT pertemuan_unik UNIQUE (jadwal_id, tanggal),
    CONSTRAINT pertemuan_honor_hanya_jika_hadir CHECK (guru_hadir OR honor = 0)
);

CREATE TABLE presensi (
    id           INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pertemuan_id INTEGER    NOT NULL REFERENCES pertemuan (id) ON DELETE CASCADE,
    murid_id     INTEGER    NOT NULL REFERENCES murid (id),
    status       VARCHAR(5) NOT NULL CHECK (status IN ('hadir', 'izin', 'sakit', 'alpa')),
    CONSTRAINT presensi_unik UNIQUE (pertemuan_id, murid_id)
);

CREATE TABLE nilai (
    id             INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pendaftaran_id INTEGER      NOT NULL REFERENCES pendaftaran (id),
    jenis          VARCHAR(50)  NOT NULL CHECK (btrim(jenis) <> ''),
    skor           NUMERIC(5,2) NOT NULL CHECK (skor BETWEEN 0 AND 100),
    tanggal        DATE         NOT NULL
);

-- Status tagihan (lunas / belum jatuh tempo / menunggak) dihitung dari tabel pembayaran.
-- periode diisi tanggal 1 bulan yang ditagih (khusus SPP).
CREATE TABLE tagihan (
    id             INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    murid_id       INTEGER       NOT NULL REFERENCES murid (id),
    pendaftaran_id INTEGER       NOT NULL,
    jenis          VARCHAR(11)   NOT NULL CHECK (jenis IN ('pendaftaran', 'spp')),
    periode        DATE,
    jumlah         NUMERIC(12,2) NOT NULL CHECK (jumlah > 0),
    jatuh_tempo    DATE          NOT NULL,
    CONSTRAINT tagihan_pendaftaran_milik_murid
        FOREIGN KEY (pendaftaran_id, murid_id) REFERENCES pendaftaran (id, murid_id),
    CONSTRAINT tagihan_periode_valid CHECK (
        (jenis = 'spp' AND periode IS NOT NULL AND EXTRACT(DAY FROM periode) = 1)
        OR (jenis = 'pendaftaran' AND periode IS NULL)
    )
);

CREATE UNIQUE INDEX tagihan_spp_unik ON tagihan (pendaftaran_id, periode) WHERE jenis = 'spp';
-- Biaya pendaftaran sekali per murid.
CREATE UNIQUE INDEX tagihan_pendaftaran_per_murid ON tagihan (murid_id) WHERE jenis = 'pendaftaran';

CREATE TABLE pembayaran (
    id         INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tagihan_id INTEGER       NOT NULL REFERENCES tagihan (id),
    tanggal    DATE          NOT NULL,
    jumlah     NUMERIC(12,2) NOT NULL CHECK (jumlah > 0),
    metode     VARCHAR(20)   NOT NULL CHECK (btrim(metode) <> '')
);

CREATE TABLE pengeluaran (
    id         INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kategori   VARCHAR(50)   NOT NULL CHECK (btrim(kategori) <> ''),
    tanggal    DATE          NOT NULL,
    jumlah     NUMERIC(12,2) NOT NULL CHECK (jumlah > 0),
    keterangan TEXT,
    guru_id    INTEGER REFERENCES guru (id)
);

CREATE INDEX idx_pendaftaran_kelas   ON pendaftaran (kelas_id);
CREATE INDEX idx_pertemuan_tanggal   ON pertemuan (tanggal);
CREATE INDEX idx_pertemuan_guru      ON pertemuan (guru_id);
CREATE INDEX idx_presensi_murid      ON presensi (murid_id);
CREATE INDEX idx_nilai_pendaftaran   ON nilai (pendaftaran_id);
CREATE INDEX idx_tagihan_murid       ON tagihan (murid_id);
CREATE INDEX idx_pembayaran_tagihan  ON pembayaran (tagihan_id);
CREATE INDEX idx_pembayaran_tanggal  ON pembayaran (tanggal);
CREATE INDEX idx_pengeluaran_tanggal ON pengeluaran (tanggal);

COMMIT;
