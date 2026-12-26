-- V18__binset_and_bin.sql — Master kelompok BIN kartu kredit/debit (binset & bin) beserta akses menu

-- 1. Tabel binset (kelompok BIN kartu kredit/debit)
CREATE TABLE IF NOT EXISTS binset (
    binset_id   SMALLINT PRIMARY KEY,
    binset_name VARCHAR(60) NOT NULL UNIQUE,
    is_active   BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE SEQUENCE IF NOT EXISTS binset_id_seq START 1;

-- 2. Tabel bin (daftar awalan 4-8 digit kartu kredit/debit, unik per binset)
CREATE TABLE IF NOT EXISTS bin (
    binset_id  SMALLINT   NOT NULL REFERENCES binset(binset_id) ON DELETE CASCADE,
    bin_number VARCHAR(8) NOT NULL,
    PRIMARY KEY (binset_id, bin_number),
    CONSTRAINT chk_bin_number_digits CHECK (bin_number ~ '^[0-9]{4,8}$')
);

CREATE INDEX IF NOT EXISTS idx_bin_number ON bin(bin_number);

-- 3. Sample data awal binset & bin
INSERT INTO binset (binset_id, binset_name, is_active) VALUES
(1, 'BCA Credit Card (Visa & Mastercard)', TRUE),
(2, 'BCA Debit / Paspor BCA', TRUE),
(3, 'Mandiri Credit Card', TRUE),
(4, 'Mandiri Debit', TRUE),
(5, 'BNI Credit & Debit Priority', TRUE),
(6, 'Promo Kartu Lama (Nonaktif)', FALSE)
ON CONFLICT (binset_id) DO UPDATE
SET binset_name = EXCLUDED.binset_name,
    is_active   = EXCLUDED.is_active;

INSERT INTO bin (binset_id, bin_number) VALUES
(1, '455633'), (1, '457503'), (1, '542168'), (1, '524096'),
(2, '518446'), (2, '526051'), (2, '601900'),
(3, '414931'), (3, '425859'), (3, '557338'), (3, '517839'),
(4, '409766'), (4, '461700'), (4, '603298'),
(5, '410505'), (5, '524324'), (5, '526422'),
(6, '400012'), (6, '510099')
ON CONFLICT (binset_id, bin_number) DO NOTHING;

SELECT setval('binset_id_seq', GREATEST(COALESCE((SELECT MAX(binset_id) FROM binset), 0), 1), true);
ALTER TABLE binset ALTER COLUMN binset_id SET DEFAULT nextval('binset_id_seq');

-- 4. Default hak akses menu binset untuk ADMIN, SUPERVISOR, dan MANAGER
INSERT INTO role_menu (role_id, menu_key)
SELECT r.role_id, 'binset'
FROM role r
WHERE r.role_id IN (1, 2, 5)
ON CONFLICT (role_id, menu_key) DO NOTHING;
