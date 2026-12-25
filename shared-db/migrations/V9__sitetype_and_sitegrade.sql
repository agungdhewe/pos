-- V9__sitetype_and_sitegrade.sql — Master sitetype & sitegrade beserta relasinya pada tabel site

-- 1. Tabel sitetype (setiap site memiliki 1 sitetype_id)
CREATE TABLE IF NOT EXISTS sitetype (
    sitetype_id   SMALLINT PRIMARY KEY,
    sitetype_name VARCHAR(30) NOT NULL UNIQUE
);

INSERT INTO sitetype (sitetype_id, sitetype_name) VALUES
(1, 'Main Store'),
(2, 'Temporary Store'),
(3, 'Bazar'),
(4, 'Staffsale')
ON CONFLICT (sitetype_id) DO UPDATE
SET sitetype_name = EXCLUDED.sitetype_name;

CREATE SEQUENCE IF NOT EXISTS sitetype_id_seq START 1;
SELECT setval('sitetype_id_seq', GREATEST(COALESCE((SELECT MAX(sitetype_id) FROM sitetype), 0), 1), true);
ALTER TABLE sitetype ALTER COLUMN sitetype_id SET DEFAULT nextval('sitetype_id_seq');

-- 2. Tabel sitegrade (setiap site memiliki 1 sitegrade_id)
CREATE TABLE IF NOT EXISTS sitegrade (
    sitegrade_id   SMALLINT PRIMARY KEY,
    sitegrade_name VARCHAR(30) NOT NULL UNIQUE
);

INSERT INTO sitegrade (sitegrade_id, sitegrade_name) VALUES
(1, 'A'),
(2, 'B'),
(3, 'C')
ON CONFLICT (sitegrade_id) DO UPDATE
SET sitegrade_name = EXCLUDED.sitegrade_name;

CREATE SEQUENCE IF NOT EXISTS sitegrade_id_seq START 1;
SELECT setval('sitegrade_id_seq', GREATEST(COALESCE((SELECT MAX(sitegrade_id) FROM sitegrade), 0), 1), true);
ALTER TABLE sitegrade ALTER COLUMN sitegrade_id SET DEFAULT nextval('sitegrade_id_seq');

-- 3. Tambahkan kolom sitetype_id & sitegrade_id pada tabel site
ALTER TABLE site
    ADD COLUMN IF NOT EXISTS sitetype_id  SMALLINT NOT NULL DEFAULT 1 REFERENCES sitetype(sitetype_id) ON DELETE RESTRICT,
    ADD COLUMN IF NOT EXISTS sitegrade_id SMALLINT NOT NULL DEFAULT 1 REFERENCES sitegrade(sitegrade_id) ON DELETE RESTRICT;

CREATE INDEX IF NOT EXISTS idx_site_sitetype_id ON site(sitetype_id);
CREATE INDEX IF NOT EXISTS idx_site_sitegrade_id ON site(sitegrade_id);

-- Variasi data awal untuk cabang existing (jika sudah ada dari seed/migrasi sebelumnya)
UPDATE site SET sitetype_id = 1, sitegrade_id = 1 WHERE site_id IN (1, 2, 4, 5, 14);
UPDATE site SET sitetype_id = 1, sitegrade_id = 2 WHERE site_id IN (3, 6, 7, 9, 13);
UPDATE site SET sitetype_id = 1, sitegrade_id = 3 WHERE site_id IN (8, 10, 11);
UPDATE site SET sitetype_id = 2, sitegrade_id = 3 WHERE site_id = 12;
UPDATE site SET sitetype_id = 3, sitegrade_id = 3 WHERE site_id = 15;
