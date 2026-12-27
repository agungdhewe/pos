-- V3__season_group_category.sql
-- Master Season (sea), Group (gro), Category (ctg), relasi FK ke sku, & akses menu ADMIN.

-- ============================================================================
-- 1. Tabel Master Season (sea)
-- ============================================================================
CREATE TABLE IF NOT EXISTS sea (
    sea_id    SMALLINT PRIMARY KEY CHECK (sea_id BETWEEN 100 AND 999),
    sea_code  VARCHAR(4) NOT NULL UNIQUE,
    sea_name  VARCHAR(30) NOT NULL UNIQUE,
    sea_year  SMALLINT NOT NULL CHECK (sea_year BETWEEN 2000 AND 2099),
    seagroup  VARCHAR(2) NOT NULL CHECK (seagroup IN ('SS', 'FW')),
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

COMMENT ON TABLE sea IS 'Master musim/koleksi (season) produk yang dirujuk oleh sku.sea_id dan promoitem_target (SEASON).';
COMMENT ON COLUMN sea.sea_id IS 'Primary key ID season 3 digit: ((sea_year % 100) * 10) + (1=SS, 2=FW), mis. 251=SS25, 252=FW25.';
COMMENT ON COLUMN sea.sea_code IS 'Kode singkat unik season (4 karakter, mis. SS25, FW25).';
COMMENT ON COLUMN sea.sea_name IS 'Nama lengkap unik season (maks. 30 karakter).';
COMMENT ON COLUMN sea.sea_year IS 'Tahun koleksi 4 digit (2000..2099).';
COMMENT ON COLUMN sea.seagroup IS 'Grup musim: SS (Spring Summer) atau FW (Fall Winter).';
COMMENT ON COLUMN sea.is_active IS 'Status aktif/nonaktif season.';

-- ============================================================================
-- 2. Tabel Master Group (gro)
-- ============================================================================
CREATE SEQUENCE IF NOT EXISTS gro_id_seq START 1;

CREATE TABLE IF NOT EXISTS gro (
    gro_id    INTEGER PRIMARY KEY DEFAULT nextval('gro_id_seq'),
    gro_name  VARCHAR(60) NOT NULL UNIQUE,
    gro_descr VARCHAR(255)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_gro_name_lower ON gro (LOWER(gro_name));

COMMENT ON TABLE gro IS 'Master grup produk tingkat atas (1 Group memiliki banyak Category).';
COMMENT ON COLUMN gro.gro_id IS 'Primary key ID grup produk.';
COMMENT ON COLUMN gro.gro_name IS 'Nama unik grup produk (mis. FOOTWEAR, APPAREL, BAGS, BEAUTY).';
COMMENT ON COLUMN gro.gro_descr IS 'Deskripsi atau keterangan tambahan grup produk.';

-- ============================================================================
-- 3. Tabel Master Category (ctg)
-- ============================================================================
CREATE SEQUENCE IF NOT EXISTS ctg_id_seq START 1;

CREATE TABLE IF NOT EXISTS ctg (
    ctg_id    INTEGER PRIMARY KEY DEFAULT nextval('ctg_id_seq'),
    ctg_code  VARCHAR(10) NOT NULL UNIQUE,
    ctg_name  VARCHAR(60) NOT NULL UNIQUE,
    ctg_descr VARCHAR(255),
    gro_id    INTEGER NOT NULL REFERENCES gro(gro_id) ON DELETE RESTRICT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX IF NOT EXISTS idx_ctg_gro_id ON ctg(gro_id);

COMMENT ON TABLE ctg IS 'Master kategori produk yang bernaung di bawah satu grup produk (gro).';
COMMENT ON COLUMN ctg.ctg_id IS 'Primary key ID kategori produk.';
COMMENT ON COLUMN ctg.ctg_code IS 'Kode unik kategori (maks. 10 karakter, huruf kapital, mis. SEPATU, TAS).';
COMMENT ON COLUMN ctg.ctg_name IS 'Nama unik kategori produk (maks. 60 karakter).';
COMMENT ON COLUMN ctg.ctg_descr IS 'Deskripsi atau keterangan tambahan kategori.';
COMMENT ON COLUMN ctg.gro_id IS 'Referensi grup produk induk (gro.gro_id).';
COMMENT ON COLUMN ctg.is_active IS 'Status aktif/nonaktif kategori.';

-- ============================================================================
-- 4. Data Master Awal & Penyelarasan Data Existing pada sku
-- ============================================================================
INSERT INTO sea (sea_id, sea_code, sea_name, sea_year, seagroup, is_active) VALUES
(241, 'SS24', 'Spring Summer 2024', 2024, 'SS', FALSE),
(242, 'FW24', 'Fall Winter 2024',   2024, 'FW', FALSE),
(251, 'SS25', 'Spring Summer 2025', 2025, 'SS', TRUE),
(252, 'FW25', 'Fall Winter 2025',   2025, 'FW', TRUE),
(261, 'SS26', 'Spring Summer 2026', 2026, 'SS', TRUE),
(262, 'FW26', 'Fall Winter 2026',   2026, 'FW', TRUE)
ON CONFLICT (sea_id) DO UPDATE
SET sea_code  = EXCLUDED.sea_code,
    sea_name  = EXCLUDED.sea_name,
    sea_year  = EXCLUDED.sea_year,
    seagroup  = EXCLUDED.seagroup,
    is_active = EXCLUDED.is_active;

INSERT INTO gro (gro_id, gro_name, gro_descr) VALUES
(10, 'FOOTWEAR',  'Sepatu dan sandal pria maupun wanita'),
(15, 'APPAREL',   'Pakaian fashion dewasa dan kasual'),
(20, 'BAGS',      'Tas kerja, ransel, tote bag, dan tas bahu'),
(30, 'LUGGAGE',   'Koper dan perlengkapan perjalanan'),
(35, 'WATCHES',   'Jam tangan dan aksesoris gaya hidup'),
(40, 'BEAUTY',    'Kosmetik, perawatan kulit (skincare), dan parfum'),
(50, 'KIDS',      'Mainan edukasi, perlengkapan bayi, dan pakaian anak'),
(60, 'HOME',      'Perlengkapan rumah tangga, bedding, dan dapur')
ON CONFLICT (gro_id) DO UPDATE
SET gro_name  = EXCLUDED.gro_name,
    gro_descr = EXCLUDED.gro_descr;

INSERT INTO ctg (ctg_id, ctg_code, ctg_name, ctg_descr, gro_id, is_active) VALUES
(101, 'SEPATU',     'Sepatu',            'Sepatu kasual, formal, dan sneakers',          10, TRUE),
(102, 'SANDAL',     'Sandal',            'Sandal santai dan fashion',                    10, TRUE),
(103, 'FOOT_ACC',   'Aksesoris Sepatu',  'Insole, tali sepatu, dan perawatan sepatu',    10, TRUE),
(151, 'ATASAN',     'Atasan & Polo',     'Kaos polo, kemeja, dan jaket',                 15, TRUE),
(152, 'BAWAHAN',    'Celana & Denim',    'Celana panjang, chino, dan jeans',             15, TRUE),
(201, 'TAS',        'Tas & Ransel',      'Tas tangan, ransel, dan tas kerja',            20, TRUE),
(202, 'DOMPET',     'Dompet & Pouch',    'Dompet kulit dan organizer kecil',             20, TRUE),
(203, 'TAS_TRVL',   'Tas Travel',        'Duffel bag dan cabin organizer',               20, TRUE),
(301, 'KOPER',      'Koper Spinner',     'Koper kabin dan bagasi ukuran besar',          30, TRUE),
(302, 'OUT_SANDAL', 'Sandal Outlet',     'Koleksi sandal clearance outlet',              30, TRUE),
(303, 'OUT_TAS',    'Tas Outlet',        'Koleksi tas clearance outlet',                 30, TRUE),
(351, 'JAM',        'Jam Tangan',        'Jam tangan analog, chronograph, dan digital',  35, TRUE),
(401, 'SKINCARE',   'Perawatan Kulit',   'Serum, krim malam, pembersih, dan essence',    40, TRUE),
(402, 'PARFUM',     'Parfum & Mist',     'Eau de Parfum, Eau de Toilette, dan body mist',40, TRUE),
(403, 'KOSMETIK',   'Makeup & Kosmetik', 'Lip velvet, foundation, dan riasan wajah',     40, TRUE),
(501, 'MAINAN',     'Mainan Anak',       'Building set, diecast, dan mainan edukasi',    50, TRUE),
(502, 'BAYI',       'Perlengkapan Bayi', 'Pakaian bayi baru lahir dan botol susu',       50, TRUE),
(503, 'PKN_ANAK',   'Pakaian Anak',      'Kaos, celana, dan jaket anak',                 50, TRUE),
(601, 'BEDDING',    'Kamar Tidur',       'Bantal, sprei, dan perlengkapan tidur',        60, TRUE),
(602, 'DAPUR',      'Peralatan Dapur',   'Pisau dapur, panci, dan mesin kopi',           60, TRUE),
(603, 'DEKORASI',   'Dekorasi Rumah',    'Kotak penyimpanan dan aksesori interior',      60, TRUE)
ON CONFLICT (ctg_id) DO UPDATE
SET ctg_code  = EXCLUDED.ctg_code,
    ctg_name  = EXCLUDED.ctg_name,
    ctg_descr = EXCLUDED.ctg_descr,
    gro_id    = EXCLUDED.gro_id,
    is_active = EXCLUDED.is_active;

SELECT setval('gro_id_seq', GREATEST(COALESCE((SELECT MAX(gro_id) FROM gro), 0), 1), true);
SELECT setval('ctg_id_seq', GREATEST(COALESCE((SELECT MAX(ctg_id) FROM ctg), 0), 1), true);

-- Pastikan baris sku existing memiliki sea_id valid sebelum memasang FK ke sea
UPDATE sku
SET sea_id = 262
WHERE sea_id IS NOT NULL
  AND sea_id NOT IN (SELECT sea_id FROM sea);

-- Pasang FK & index pada sku -> gro, ctg, sea
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_sku_gro') THEN
        ALTER TABLE sku ADD CONSTRAINT fk_sku_gro FOREIGN KEY (gro_id) REFERENCES gro(gro_id) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_sku_ctg') THEN
        ALTER TABLE sku ADD CONSTRAINT fk_sku_ctg FOREIGN KEY (ctg_id) REFERENCES ctg(ctg_id) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_sku_sea') THEN
        ALTER TABLE sku ADD CONSTRAINT fk_sku_sea FOREIGN KEY (sea_id) REFERENCES sea(sea_id) ON DELETE RESTRICT;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_sku_gro_id ON sku(gro_id);
CREATE INDEX IF NOT EXISTS idx_sku_ctg_id ON sku(ctg_id);
CREATE INDEX IF NOT EXISTS idx_sku_sea_id ON sku(sea_id);

-- ============================================================================
-- 5. Bersihkan constraint lama (pra-rename promo_item) & Akses Menu ADMIN
-- ============================================================================
ALTER TABLE promoitem_target
    DROP CONSTRAINT IF EXISTS promo_item_target_type_check,
    DROP CONSTRAINT IF EXISTS promo_item_item_role_check;

INSERT INTO role_menu (role_id, menu_key)
SELECT 1, m FROM unnest(ARRAY['season', 'group', 'category']) AS m
WHERE EXISTS (SELECT 1 FROM role WHERE role_id = 1)
ON CONFLICT (role_id, menu_key) DO NOTHING;
