-- Pembaruan database yang dibuat SEBELUM tahap 4. Aman dijalankan lebih dari sekali; data tidak diubah.
--   psql -U postgres -d kursusku -v ON_ERROR_STOP=1 -f sql/upgrade_tahap4.sql
-- Database baru tidak memerlukannya karena schema.sql sudah memuatnya.

BEGIN;

-- Biaya pendaftaran ditagih sekali per murid (sebelumnya dibatasi per pendaftaran kelas).
CREATE UNIQUE INDEX IF NOT EXISTS tagihan_pendaftaran_per_murid ON tagihan (murid_id) WHERE jenis = 'pendaftaran';
DROP INDEX IF EXISTS tagihan_pendaftaran_unik;

COMMIT;
