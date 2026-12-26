-- V13__promo_multi_brand_and_bundle_price.sql — Multi-Brand Promo (promo_brand), Harga Bundling (bundle_price), & sample jadwal promo

-- 1. Tabel relasi promo_brand (1 Promo dapat memilih > 1 Brand; kosong = semua Brand dalam cakupan Unit/Partner)
CREATE TABLE IF NOT EXISTS promo_brand (
    promo_id BIGINT  NOT NULL REFERENCES promo(promo_id) ON DELETE CASCADE,
    brand_id INTEGER NOT NULL REFERENCES brand(brand_id) ON DELETE RESTRICT,
    PRIMARY KEY (promo_id, brand_id)
);

CREATE INDEX IF NOT EXISTS idx_promo_brand_brand_id ON promo_brand(brand_id);

-- Migrasi data lama dari promo.brand_id (jika kolom masih ada) ke promo_brand
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'promo' AND column_name = 'brand_id'
    ) THEN
        EXECUTE 'INSERT INTO promo_brand (promo_id, brand_id) SELECT promo_id, brand_id FROM promo WHERE brand_id IS NOT NULL ON CONFLICT (promo_id, brand_id) DO NOTHING';
        ALTER TABLE promo DROP CONSTRAINT IF EXISTS fk_promo_brand;
        ALTER TABLE promo DROP COLUMN brand_id;
    END IF;
END $$;

-- 2. Kolom bundle_price pada promo untuk menyimpan harga paket tetap pada tipe promo BUNDLE
ALTER TABLE promo
    ADD COLUMN IF NOT EXISTS bundle_price DECIMAL(15, 2);

-- Update contoh promo BUNDLE (promo_id = 4) agar menggunakan skema BUNDLE_PRICE
UPDATE promo
SET discount_type  = 'BUNDLE_PRICE',
    bundle_price   = 3899000.00,
    discount_value = 0.00
WHERE promo_id = 4 AND bundle_price IS NULL;

-- Contoh multi-brand pada promo konsinyasi Mitra Mode (promo_id = 11: CLARKS 102, FURLA 116, COACH 117)
INSERT INTO promo_brand (promo_id, brand_id)
SELECT v.promo_id, v.brand_id
FROM (VALUES (11::bigint, 102), (11::bigint, 116), (11::bigint, 117)) AS v(promo_id, brand_id)
WHERE EXISTS (SELECT 1 FROM promo p WHERE p.promo_id = v.promo_id)
  AND EXISTS (SELECT 1 FROM brand b WHERE b.brand_id = v.brand_id)
ON CONFLICT (promo_id, brand_id) DO NOTHING;

-- 3. Contoh Promo berstatus FINISH (sudah lewat) dan PENDING (belum berjalan) untuk pengujian urutan & tampilan grid
INSERT INTO promo (
    promo_id, promo_code, promo_name, promo_type, unit_id, partner_id,
    start_at, end_at, priority, is_combinable, min_tx_amount,
    discount_type, discount_value, bundle_price, max_discount_amount, sync_version, is_active
)
SELECT
    13, 'NOV-FOOTWEAR-FEST', 'Festival Sepatu November (Berakhir)', 'ITEM_DISC', 1, NULL,
    (CURRENT_DATE - INTERVAL '40 days')::timestamp,
    (CURRENT_DATE - INTERVAL '10 days') + TIME '23:59:59',
    30, FALSE, 0.00, 'RATE', 15.00, NULL, 300000.00,
    COALESCE((SELECT MAX(sync_version) FROM promo), 12) + 1, TRUE
WHERE EXISTS (SELECT 1 FROM unit WHERE unit_id = 1)
ON CONFLICT (promo_id) DO NOTHING;

INSERT INTO promo_brand (promo_id, brand_id)
SELECT v.promo_id, v.brand_id
FROM (VALUES (13::bigint, 101), (13::bigint, 103)) AS v(promo_id, brand_id)
WHERE EXISTS (SELECT 1 FROM promo p WHERE p.promo_id = v.promo_id)
  AND EXISTS (SELECT 1 FROM brand b WHERE b.brand_id = v.brand_id)
ON CONFLICT (promo_id, brand_id) DO NOTHING;

INSERT INTO promo (
    promo_id, promo_code, promo_name, promo_type, unit_id, partner_id,
    start_at, end_at, priority, is_combinable, min_tx_amount,
    discount_type, discount_value, bundle_price, max_discount_amount, sync_version, is_active
)
SELECT
    14, 'NEXTMONTH-BUNDLE', 'Paket Bundling Koleksi Baru (Terjadwal)', 'BUNDLE', 1, 1,
    (CURRENT_DATE + INTERVAL '10 days')::timestamp,
    (CURRENT_DATE + INTERVAL '40 days') + TIME '23:59:59',
    25, FALSE, 0.00, 'BUNDLE_PRICE', 0.00, 4250000.00, NULL,
    COALESCE((SELECT MAX(sync_version) FROM promo), 13) + 1, TRUE
WHERE EXISTS (SELECT 1 FROM unit WHERE unit_id = 1)
  AND EXISTS (SELECT 1 FROM partner WHERE partner_id = 1)
ON CONFLICT (promo_id) DO NOTHING;

INSERT INTO promo_brand (promo_id, brand_id)
SELECT v.promo_id, v.brand_id
FROM (VALUES (14::bigint, 102), (14::bigint, 117)) AS v(promo_id, brand_id)
WHERE EXISTS (SELECT 1 FROM promo p WHERE p.promo_id = v.promo_id)
  AND EXISTS (SELECT 1 FROM brand b WHERE b.brand_id = v.brand_id)
ON CONFLICT (promo_id, brand_id) DO NOTHING;
