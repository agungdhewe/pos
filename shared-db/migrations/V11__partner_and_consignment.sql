-- V11__partner_and_consignment.sql — Master Partner (Konsinyasi), Role PARTNER, & relasi pada Brand, SKU, Sales Tx Item, Promo, Salesperson, dan User

-- ============================================================================
-- 1. Tabel Master Partner (Pemilik SKU / Brand apabila Consignment)
-- ============================================================================
CREATE TABLE IF NOT EXISTS partner (
    partner_id   INTEGER PRIMARY KEY,
    partner_name VARCHAR(255) NOT NULL UNIQUE,
    is_active    BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO partner (partner_id, partner_name, is_active) VALUES
(1, 'PT Mitra Mode Nusantara', TRUE),
(2, 'PT Kosmetik Prestige Indonesia', TRUE),
(3, 'PT Koper & Gaya Hidup Prima', TRUE),
(4, 'PT Mainan Edukasi Anak Bangsa', TRUE),
(5, 'PT Hunian Nyaman Sejahtera', TRUE),
(6, 'CV Busana Outlet Mandiri', FALSE)
ON CONFLICT (partner_id) DO UPDATE
SET partner_name = EXCLUDED.partner_name,
    is_active    = EXCLUDED.is_active;

CREATE SEQUENCE IF NOT EXISTS partner_id_seq START 1;
SELECT setval('partner_id_seq', GREATEST(COALESCE((SELECT MAX(partner_id) FROM partner), 0), 1), true);
ALTER TABLE partner ALTER COLUMN partner_id SET DEFAULT nextval('partner_id_seq');

-- ============================================================================
-- 2. Tambahkan Role "PARTNER" pada tabel role
-- ============================================================================
INSERT INTO role (role_id, role_code, role_name) VALUES
(1, 'ADMIN', 'Administrator'),
(2, 'SUPERVISOR', 'Supervisor'),
(3, 'CASHIER', 'Kasir'),
(4, 'PARTNER', 'Partner')
ON CONFLICT (role_id) DO UPDATE
SET role_code = EXCLUDED.role_code,
    role_name = EXCLUDED.role_name;

-- ============================================================================
-- 3. Tambahkan is_consignment & partner_id pada brand
--    Rule: is_consignment = TRUE -> partner_id WAJIB diisi; FALSE -> partner_id WAJIB NULL
-- ============================================================================
ALTER TABLE brand
    ADD COLUMN IF NOT EXISTS is_consignment BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS partner_id     INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_brand_consignment_partner') THEN
        ALTER TABLE brand ADD CONSTRAINT chk_brand_consignment_partner CHECK (
            (is_consignment = TRUE AND partner_id IS NOT NULL)
            OR (is_consignment = FALSE AND partner_id IS NULL)
        );
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_brand_partner_id ON brand(partner_id);

-- Contoh data Brand Consignment pada brand yang sudah ada
UPDATE brand SET is_consignment = TRUE, partner_id = 1 WHERE brand_id IN (102, 109, 116, 117);
UPDATE brand SET is_consignment = TRUE, partner_id = 3 WHERE brand_id IN (204, 209);
UPDATE brand SET is_consignment = TRUE, partner_id = 2 WHERE brand_id IN (405, 408);
UPDATE brand SET is_consignment = TRUE, partner_id = 4 WHERE brand_id IN (502, 508);
UPDATE brand SET is_consignment = TRUE, partner_id = 5 WHERE brand_id IN (601, 608);

-- ============================================================================
-- 4. Tambahkan is_consignment & partner_id pada sku
--    Rule: is_consignment = TRUE -> partner_id WAJIB diisi; FALSE -> partner_id WAJIB NULL
-- ============================================================================
ALTER TABLE sku
    ADD COLUMN IF NOT EXISTS is_consignment BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS partner_id     INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_sku_consignment_partner') THEN
        ALTER TABLE sku ADD CONSTRAINT chk_sku_consignment_partner CHECK (
            (is_consignment = TRUE AND partner_id IS NOT NULL)
            OR (is_consignment = FALSE AND partner_id IS NULL)
        );
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_sku_partner_id ON sku(partner_id);

-- Selaraskan contoh SKU pada Brand yang berstatus Consignment
UPDATE sku s
SET is_consignment = TRUE,
    partner_id     = b.partner_id,
    updated_at     = CURRENT_TIMESTAMP,
    sync_version   = nextval('sku_sync_version_seq')
FROM brand b
WHERE b.brand_id = s.brand_id
  AND b.is_consignment = TRUE
  AND (s.is_consignment IS DISTINCT FROM TRUE OR s.partner_id IS DISTINCT FROM b.partner_id);

-- ============================================================================
-- 5. Tambahkan partner_id pada sales_tx_item (snapshot pemilik SKU saat transaksi)
--    Catatan: sales_tx_item bersifat immutable (tidak boleh di-UPDATE)
-- ============================================================================
ALTER TABLE sales_tx_item
    ADD COLUMN IF NOT EXISTS partner_id INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT;

CREATE INDEX IF NOT EXISTS idx_sales_tx_item_partner_id ON sales_tx_item(partner_id);

-- ============================================================================
-- 6. Tambahkan partner_id pada promo
--    Rule: jika partner_id diisi, promo hanya berlaku untuk SKU milik partner tersebut
-- ============================================================================
ALTER TABLE promo
    ADD COLUMN IF NOT EXISTS partner_id INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT;

CREATE INDEX IF NOT EXISTS idx_promo_partner_id ON promo(partner_id);

-- Contoh Promo khusus SKU milik Partner 1 (PT Mitra Mode Nusantara)
INSERT INTO promo (
    promo_id, promo_code, promo_name, promo_type, unit_id, brand_id, partner_id,
    start_at, end_at, priority, is_combinable, min_tx_amount,
    discount_type, discount_value, max_discount_amount, sync_version, is_active
)
SELECT
    11, 'MITRAMODE-10PCT', 'Diskon 10% Koleksi Konsinyasi Mitra Mode', 'ITEM_DISC', 1, NULL, 1,
    '2026-01-01 00:00:00'::timestamp, '2026-12-31 23:59:59'::timestamp, 14, TRUE, 0.00,
    'RATE', 10.00, 350000.00, COALESCE((SELECT MAX(sync_version) FROM promo), 10) + 1, TRUE
WHERE EXISTS (SELECT 1 FROM unit WHERE unit_id = 1)
  AND EXISTS (SELECT 1 FROM partner WHERE partner_id = 1)
ON CONFLICT (promo_id) DO UPDATE
SET partner_id = EXCLUDED.partner_id;

INSERT INTO promo_item (promo_item_id, promo_id, target_type, target_code, min_qty, item_role)
SELECT 12, 11, 'SKU', 'CLK-SP-001', 1.000, 'TRIGGER'
WHERE EXISTS (SELECT 1 FROM promo WHERE promo_id = 11)
  AND EXISTS (SELECT 1 FROM sku WHERE sku_code = 'CLK-SP-001')
ON CONFLICT (promo_item_id) DO NOTHING;

-- ============================================================================
-- 7. Tambahkan partner_id pada salesperson (opsional: boleh diisi / boleh NULL)
-- ============================================================================
ALTER TABLE salesperson
    ADD COLUMN IF NOT EXISTS partner_id INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT;

CREATE INDEX IF NOT EXISTS idx_salesperson_partner_id ON salesperson(partner_id);

-- Contoh Salesperson SPG milik Partner konsinyasi
UPDATE salesperson SET partner_id = 1 WHERE salesperson_id IN (2, 6) AND partner_id IS NULL;
UPDATE salesperson SET partner_id = 2 WHERE salesperson_id IN (4, 12) AND partner_id IS NULL;
UPDATE salesperson SET partner_id = 3 WHERE salesperson_id IN (14, 15) AND partner_id IS NULL;

-- ============================================================================
-- 8. Tambahkan partner_id pada "user" beserta validasi Role "PARTNER"
--    Rule: Role = PARTNER -> partner_id WAJIB diisi; Role <> PARTNER -> partner_id WAJIB NULL
-- ============================================================================
ALTER TABLE "user"
    ADD COLUMN IF NOT EXISTS partner_id INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT;

CREATE INDEX IF NOT EXISTS idx_user_partner_id ON "user"(partner_id);

CREATE OR REPLACE FUNCTION validate_user_partner_role()
RETURNS TRIGGER AS $$
DECLARE
    v_role_code VARCHAR(20);
BEGIN
    SELECT role_code INTO v_role_code FROM role WHERE role_id = NEW.role_id;
    IF v_role_code IS NULL THEN
        RAISE EXCEPTION 'Invalid role_id: %', NEW.role_id;
    END IF;

    IF UPPER(v_role_code) = 'PARTNER' AND NEW.partner_id IS NULL THEN
        RAISE EXCEPTION 'User dengan role PARTNER wajib mengisi partner_id';
    ELSIF UPPER(v_role_code) <> 'PARTNER' AND NEW.partner_id IS NOT NULL THEN
        RAISE EXCEPTION 'User dengan role % (bukan PARTNER) tidak boleh mengisi partner_id', v_role_code;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_user_partner_role_check ON "user";
CREATE TRIGGER trg_user_partner_role_check
    BEFORE INSERT OR UPDATE ON "user"
    FOR EACH ROW EXECUTE FUNCTION validate_user_partner_role();

-- Contoh data User dengan Role PARTNER (role_id = 4)
INSERT INTO "user" (user_id, username, full_name, email, role_id, partner_id, password_hash, pin_hash, is_active)
SELECT v.user_id, v.username, v.full_name, v.email, v.role_id, v.partner_id, v.password_hash, v.pin_hash, v.is_active
FROM (VALUES
    (11::bigint, 'partner_mode',   'PIC PT Mitra Mode Nusantara',        'pic@mitramode.co.id',        4::smallint, 1, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', NULL, TRUE),
    (12::bigint, 'partner_beauty', 'PIC PT Kosmetik Prestige Indonesia', 'pic@kosmetikprestige.co.id', 4::smallint, 2, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', NULL, TRUE),
    (13::bigint, 'partner_travel', 'PIC PT Koper & Gaya Hidup Prima',    'pic@koperprima.co.id',       4::smallint, 3, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', NULL, TRUE)
) AS v(user_id, username, full_name, email, role_id, partner_id, password_hash, pin_hash, is_active)
WHERE EXISTS (SELECT 1 FROM role r WHERE r.role_id = v.role_id)
  AND EXISTS (SELECT 1 FROM partner p WHERE p.partner_id = v.partner_id)
ON CONFLICT (user_id) DO UPDATE
SET role_id    = EXCLUDED.role_id,
    partner_id = EXCLUDED.partner_id;

INSERT INTO user_unit (user_id, unit_id)
SELECT v.user_id, v.unit_id
FROM (VALUES (11::bigint, 1), (12::bigint, 4), (13::bigint, 2)) AS v(user_id, unit_id)
WHERE EXISTS (SELECT 1 FROM "user" u WHERE u.user_id = v.user_id)
  AND EXISTS (SELECT 1 FROM unit un WHERE un.unit_id = v.unit_id)
ON CONFLICT (user_id, unit_id) DO NOTHING;

INSERT INTO user_site (user_id, site_id)
SELECT v.user_id, v.site_id
FROM (VALUES (11::bigint, 1), (11::bigint, 2), (12::bigint, 1), (12::bigint, 4), (13::bigint, 1)) AS v(user_id, site_id)
WHERE EXISTS (SELECT 1 FROM "user" u WHERE u.user_id = v.user_id)
  AND EXISTS (SELECT 1 FROM site s WHERE s.site_id = v.site_id)
ON CONFLICT (user_id, site_id) DO NOTHING;

SELECT setval('user_id_seq', GREATEST(COALESCE((SELECT MAX(user_id) FROM "user"), 1), 1), true);
