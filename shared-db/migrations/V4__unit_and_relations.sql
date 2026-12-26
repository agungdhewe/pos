-- V4__unit_and_relations.sql — Entitas Unit & relasi ke Brand, Site, User, dan Promo

-- 1. Tabel Master Unit Bisnis
CREATE TABLE IF NOT EXISTS unit (
    unit_id      INTEGER PRIMARY KEY,
    unit_code    VARCHAR(30) NOT NULL UNIQUE,
    unit_name    VARCHAR(90) NOT NULL,
    description  VARCHAR(255),
    is_active    BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sync_version BIGINT NOT NULL DEFAULT 1
);

INSERT INTO unit (unit_id, unit_code, unit_name, description, is_active, sync_version) VALUES
(1, 'UNIT-FSH', 'Metro Fashion & Footwear', 'Unit bisnis sepatu, sandal, tas, dan fashion utama', TRUE, 1),
(2, 'UNIT-LFS', 'Metro Lifestyle & Travel', 'Unit bisnis koper, perlengkapan travel, dan aksesoris gaya hidup', TRUE, 2),
(3, 'UNIT-OUT', 'Metro Outlet Clearance', 'Unit bisnis khusus bazaar dan clearance outlet', FALSE, 3)
ON CONFLICT (unit_id) DO NOTHING;

-- 2. Relasi Brand -> Unit (1 Brand mereferensi ke 1 Unit)
ALTER TABLE brand ADD COLUMN IF NOT EXISTS unit_id INTEGER;

UPDATE brand SET unit_id = 1 WHERE unit_id IS NULL;

INSERT INTO brand (brand_id, brand_code, brand_name, unit_id, is_active) VALUES
(101, 'GEOX', 'GEOX', 1, TRUE),
(102, 'CLARKS', 'Clarks Originals', 1, TRUE),
(201, 'SAMSONITE', 'Samsonite Travel', 2, TRUE)
ON CONFLICT (brand_id) DO UPDATE
SET unit_id = EXCLUDED.unit_id;

ALTER TABLE brand ALTER COLUMN unit_id SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_brand_unit') THEN
        ALTER TABLE brand ADD CONSTRAINT fk_brand_unit FOREIGN KEY (unit_id) REFERENCES unit(unit_id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_sku_brand') THEN
        ALTER TABLE sku ADD CONSTRAINT fk_sku_brand FOREIGN KEY (brand_id) REFERENCES brand(brand_id);
    END IF;
END $$;

-- Tambahan sample SKU & Barcode untuk Brand CLARKS (Unit 1) & SAMSONITE (Unit 2)
INSERT INTO sku (
    sku_id, sku_isdisabled, sku_code, sku_name, product_code, variance_code, skuopt_code,
    brand_id, origro, orictg, gro_id, ctg_id, sea_id,
    sellprice, disctype, discvalue, is_taxable, sync_version
) VALUES
(1007, FALSE, 'CLK-SP-001', 'Clarks Wallabee Maple Suede 42', 'WALLABEE', 'MAPLE', '42', 102, 'FOOTWEAR', 'SEPATU', 10, 101, 1, 2899000.00, 'NONE', 0.00, TRUE, 7),
(1008, FALSE, 'CLK-SD-001', 'Clarks Nature Sandal Dark Tan 41', 'NATURE-SD', 'DARK-TAN', '41', 102, 'FOOTWEAR', 'SANDAL', 10, 102, 1, 1599000.00, 'RATE', 5.00, TRUE, 8),
(2001, FALSE, 'SAM-LG-001', 'Samsonite Cosmolite Spinner 55cm Black', 'COSMOLITE', 'BLACK', '55CM', 201, 'LUGGAGE', 'KOPER', 30, 301, 1, 7499000.00, 'NONE', 0.00, TRUE, 9),
(2002, FALSE, 'SAM-BP-001', 'Samsonite Biz2Go Daypack Grey', 'BIZ2GO', 'GREY', 'OS', 201, 'BAGS', 'TAS', 20, 201, 1, 2599000.00, 'VALUE', 150000.00, TRUE, 10)
ON CONFLICT (sku_id) DO NOTHING;

INSERT INTO sku_barcode (barcode_id, sku_id, brand_id, barcode, is_primary, sync_version, is_active) VALUES
(9, 1007, 102, '5059304000011', TRUE, 9, TRUE),
(10, 1008, 102, '5059304000028', TRUE, 10, TRUE),
(11, 2001, 201, '5400520100016', TRUE, 11, TRUE),
(12, 2002, 201, '5400520100023', TRUE, 12, TRUE)
ON CONFLICT (barcode_id) DO NOTHING;

-- 3. Relasi Site -> Unit (1 Unit bisa punya lebih dari 1 Site)
ALTER TABLE site ADD COLUMN IF NOT EXISTS unit_id INTEGER;

UPDATE site SET unit_id = 1 WHERE unit_id IS NULL;

INSERT INTO site (site_id, site_code, site_name, unit_id, is_active) VALUES
(4, 'SBY01', 'Metro Tunjungan Plaza Surabaya', 2, TRUE)
ON CONFLICT (site_id) DO UPDATE
SET unit_id = EXCLUDED.unit_id;

ALTER TABLE site ALTER COLUMN unit_id SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_site_unit') THEN
        ALTER TABLE site ADD CONSTRAINT fk_site_unit FOREIGN KEY (unit_id) REFERENCES unit(unit_id);
    END IF;
END $$;

-- 4. Relasi User <-> Unit (1 User bisa manage lebih dari 1 Unit)
CREATE TABLE IF NOT EXISTS user_unit (
    user_id BIGINT  NOT NULL REFERENCES "user"(user_id) ON DELETE CASCADE,
    unit_id INTEGER NOT NULL REFERENCES unit(unit_id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, unit_id)
);

INSERT INTO "user" (user_id, username, full_name, role_id, password_hash, pin_hash, is_active)
SELECT v.user_id, v.username, v.full_name, v.role_id, v.password_hash, v.pin_hash, v.is_active
FROM (VALUES
    (4, 'spv02', 'Supervisor Lifestyle', 2, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE)
) AS v(user_id, username, full_name, role_id, password_hash, pin_hash, is_active)
WHERE EXISTS (SELECT 1 FROM role r WHERE r.role_id = v.role_id)
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO user_unit (user_id, unit_id)
SELECT v.user_id, v.unit_id
FROM (VALUES (1, 1), (1, 2), (2, 1), (2, 2), (3, 1), (4, 2)) AS v(user_id, unit_id)
WHERE EXISTS (SELECT 1 FROM "user" u WHERE u.user_id = v.user_id)
  AND EXISTS (SELECT 1 FROM unit un WHERE un.unit_id = v.unit_id)
ON CONFLICT (user_id, unit_id) DO NOTHING;

-- 5. Relasi Promo -> Unit & Brand
-- Rule: promo berlaku untuk 1 brand yang sama (brand_id IS NOT NULL), atau semua barang di 1 unit yang sama (brand_id IS NULL)
ALTER TABLE promo
    ADD COLUMN IF NOT EXISTS unit_id  INTEGER,
    ADD COLUMN IF NOT EXISTS brand_id INTEGER;

UPDATE promo SET unit_id = 1, brand_id = 101 WHERE promo_id IN (1, 3, 4) AND unit_id IS NULL;
UPDATE promo SET unit_id = 1, brand_id = NULL WHERE promo_id = 2 AND unit_id IS NULL;
UPDATE promo SET unit_id = 1 WHERE unit_id IS NULL;

ALTER TABLE promo ALTER COLUMN unit_id SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_promo_unit') THEN
        ALTER TABLE promo ADD CONSTRAINT fk_promo_unit FOREIGN KEY (unit_id) REFERENCES unit(unit_id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_promo_brand') THEN
        ALTER TABLE promo ADD CONSTRAINT fk_promo_brand FOREIGN KEY (brand_id) REFERENCES brand(brand_id);
    END IF;
END $$;

-- Perluas check constraint target_type pada promo_item agar mendukung 'UNIT'
ALTER TABLE promo_item DROP CONSTRAINT IF EXISTS promo_item_target_type_check;
ALTER TABLE promo_item ADD CONSTRAINT promo_item_target_type_check
    CHECK (target_type IN ('UNIT', 'BRAND', 'CATEGORY', 'SKU'));

-- Tambahan sample Promo untuk semua barang di 1 Unit vs 1 Brand spesifik di Unit 2
INSERT INTO promo (
    promo_id, promo_code, promo_name, promo_type, unit_id, brand_id,
    start_at, end_at, priority, is_combinable, min_tx_amount,
    discount_type, discount_value, max_discount_amount, sync_version, is_active
) VALUES
(5, 'ALL-FSH-5PCT', 'Diskon 5% Semua Barang Unit Fashion', 'ITEM_DISC', 1, NULL,
 '2026-12-01 00:00:00', '2026-12-31 23:59:59', 50, TRUE, 0.00,
 'RATE', 5.00, 250000.00, 5, TRUE),
(6, 'SAM-TRAVEL-150K', 'Potongan Rp 150.000 Produk Samsonite', 'ITEM_DISC', 2, 201,
 '2026-12-01 00:00:00', '2026-12-31 23:59:59', 15, FALSE, 1500000.00,
 'VALUE', 150000.00, NULL, 6, TRUE)
ON CONFLICT (promo_id) DO NOTHING;

INSERT INTO promo_item (promo_item_id, promo_id, target_type, target_code, min_qty, item_role) VALUES
(6, 5, 'UNIT', 'UNIT-FSH', 1.000, 'TRIGGER'),
(7, 6, 'BRAND', 'SAMSONITE', 1.000, 'TRIGGER')
ON CONFLICT (promo_item_id) DO NOTHING;

INSERT INTO promo_site (promo_id, site_id) VALUES
(6, 4)
ON CONFLICT (promo_id, site_id) DO NOTHING;
