-- V14__promo_mix_match_and_group_qty.sql — Mode Pencocokan Item (MIX_MATCH vs ALL_REQUIRED) & Kuota Grup (trigger_qty, reward_qty)

ALTER TABLE promo
    ADD COLUMN IF NOT EXISTS item_match_mode VARCHAR(20)   NOT NULL DEFAULT 'MIX_MATCH',
    ADD COLUMN IF NOT EXISTS trigger_qty     DECIMAL(12,3) NOT NULL DEFAULT 1.000,
    ADD COLUMN IF NOT EXISTS reward_qty      DECIMAL(12,3) NOT NULL DEFAULT 0.000;

-- Selaraskan data sample existing:
-- Promo 3 (BUY2-SANDAL): Mix & Match beli 2 sandal dapat 1 reward
UPDATE promo
SET item_match_mode = 'MIX_MATCH',
    trigger_qty     = 2.000,
    reward_qty      = 1.000
WHERE promo_id = 3;

-- Promo 4 & 14 (Paket Set Sepatu + Tas): Wajib semua komponen (ALL_REQUIRED)
UPDATE promo
SET item_match_mode = 'ALL_REQUIRED',
    trigger_qty     = 2.000,
    reward_qty      = 0.000
WHERE promo_id IN (4, 14);

-- Contoh Promo Member Bundling Mix & Match Multi-SKU (beli minimal 3 item bebas pilih dari daftar SKU GEOX & ECCO)
INSERT INTO promo (
    promo_id, promo_code, promo_name, promo_type, unit_id, partner_id,
    start_at, end_at, priority, is_combinable, min_tx_amount,
    item_match_mode, trigger_qty, reward_qty,
    discount_type, discount_value, bundle_price, max_discount_amount, sync_version, is_active
)
SELECT
    15, 'MIX3-FOOTWEAR-SET', 'Mix & Match Beli 3 Koleksi Pilihan Rp 4.499.000', 'BUNDLE', 1, NULL,
    '2026-12-01 00:00:00'::timestamp, '2026-12-31 23:59:59'::timestamp,
    19, FALSE, 0.00,
    'MIX_MATCH', 3.000, 0.000,
    'BUNDLE_PRICE', 0.00, 4499000.00, NULL,
    COALESCE((SELECT MAX(sync_version) FROM promo), 14) + 1, TRUE
WHERE EXISTS (SELECT 1 FROM unit WHERE unit_id = 1)
ON CONFLICT (promo_id) DO NOTHING;

INSERT INTO promo_brand (promo_id, brand_id)
SELECT v.promo_id, v.brand_id
FROM (VALUES (15::bigint, 101), (15::bigint, 103), (15::bigint, 104), (15::bigint, 105)) AS v(promo_id, brand_id)
WHERE EXISTS (SELECT 1 FROM promo p WHERE p.promo_id = v.promo_id)
  AND EXISTS (SELECT 1 FROM brand b WHERE b.brand_id = v.brand_id)
ON CONFLICT (promo_id, brand_id) DO NOTHING;

INSERT INTO promo_item (promo_item_id, promo_id, target_type, target_code, min_qty, item_role)
SELECT v.promo_item_id, v.promo_id, v.target_type, v.target_code, v.min_qty, v.item_role
FROM (VALUES
    (16::bigint, 15::bigint, 'SKU', 'GEOX-SP-001', 1.000, 'TRIGGER'),
    (17::bigint, 15::bigint, 'SKU', 'GEOX-SD-001', 1.000, 'TRIGGER'),
    (18::bigint, 15::bigint, 'SKU', 'GEOX-TS-001', 1.000, 'TRIGGER'),
    (19::bigint, 15::bigint, 'SKU', 'ECCO-SP-001', 1.000, 'TRIGGER'),
    (20::bigint, 15::bigint, 'SKU', 'HP-SP-001',   1.000, 'TRIGGER'),
    (21::bigint, 15::bigint, 'SKU', 'PDR-TS-001',  1.000, 'TRIGGER')
) AS v(promo_item_id, promo_id, target_type, target_code, min_qty, item_role)
WHERE EXISTS (SELECT 1 FROM promo p WHERE p.promo_id = v.promo_id)
ON CONFLICT (promo_item_id) DO NOTHING;
