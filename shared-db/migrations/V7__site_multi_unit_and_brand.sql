-- V7__site_multi_unit_and_brand.sql — Revisi relasi Site: Multi-Unit (site_unit) & Multi-Brand (site_brand)

-- 1. Metadata & auto-increment sequence untuk site
ALTER TABLE site
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS sync_version BIGINT NOT NULL DEFAULT 1;

CREATE SEQUENCE IF NOT EXISTS site_id_seq START 1;
SELECT setval('site_id_seq', GREATEST(COALESCE((SELECT MAX(site_id) FROM site), 0), 1), true);
ALTER TABLE site ALTER COLUMN site_id SET DEFAULT nextval('site_id_seq');

-- 2. Tabel relasi site_unit (1 Site bisa memiliki >= 1 Unit)
CREATE TABLE IF NOT EXISTS site_unit (
    site_id INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    unit_id INTEGER NOT NULL REFERENCES unit(unit_id) ON DELETE RESTRICT,
    PRIMARY KEY (site_id, unit_id)
);

-- Migrasi data lama dari site.unit_id (jika kolom masih ada) ke site_unit
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'site' AND column_name = 'unit_id'
    ) THEN
        EXECUTE 'INSERT INTO site_unit (site_id, unit_id) SELECT site_id, unit_id FROM site WHERE unit_id IS NOT NULL ON CONFLICT (site_id, unit_id) DO NOTHING';
        ALTER TABLE site DROP CONSTRAINT IF EXISTS fk_site_unit;
        ALTER TABLE site DROP COLUMN unit_id;
    END IF;
END $$;

-- 3. Tabel relasi site_brand (1 Site bisa memiliki banyak Brand; kosong = semua Brand pada Unit terpilih di site_unit)
CREATE TABLE IF NOT EXISTS site_brand (
    site_id  INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    brand_id INTEGER NOT NULL REFERENCES brand(brand_id) ON DELETE RESTRICT,
    PRIMARY KEY (site_id, brand_id)
);

-- 4. Sample data representatif untuk skenario Multi-Unit & Multi-Brand pada Site:
-- JKT01 (site 1): Multi-Unit (UNIT-FSH + UNIT-LFS), site_brand kosong => otomatis semua brand di kedua unit (GEOX, CLARKS, SAMSONITE)
-- JKT02 (site 2): Multi-Unit (UNIT-FSH + UNIT-LFS), site_brand spesifik => hanya GEOX (101) & SAMSONITE (201)
-- BDG01 (site 3): Single-Unit (UNIT-FSH), site_brand spesifik => hanya GEOX (101)
-- SBY01 (site 4): Single-Unit (UNIT-LFS), site_brand kosong => otomatis semua brand di UNIT-LFS (SAMSONITE)
INSERT INTO site_unit (site_id, unit_id)
SELECT v.site_id, v.unit_id
FROM (VALUES (1, 1), (1, 2), (2, 1), (2, 2), (3, 1), (4, 2)) AS v(site_id, unit_id)
WHERE EXISTS (SELECT 1 FROM site s WHERE s.site_id = v.site_id)
  AND EXISTS (SELECT 1 FROM unit u WHERE u.unit_id = v.unit_id)
ON CONFLICT (site_id, unit_id) DO NOTHING;

INSERT INTO site_brand (site_id, brand_id)
SELECT v.site_id, v.brand_id
FROM (VALUES (2, 101), (2, 201), (3, 101)) AS v(site_id, brand_id)
WHERE EXISTS (SELECT 1 FROM site s WHERE s.site_id = v.site_id)
  AND EXISTS (SELECT 1 FROM brand b WHERE b.brand_id = v.brand_id)
ON CONFLICT (site_id, brand_id) DO NOTHING;
