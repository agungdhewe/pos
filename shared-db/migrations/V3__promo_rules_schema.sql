-- V3__promo_rules_schema.sql — Extended Promo Engine rules & sample data

ALTER TABLE promo
    ADD COLUMN IF NOT EXISTS priority            INTEGER NOT NULL DEFAULT 100,
    ADD COLUMN IF NOT EXISTS is_combinable       BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS min_tx_amount       DECIMAL(15, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS discount_type       VARCHAR(15) NOT NULL DEFAULT 'NONE',
    ADD COLUMN IF NOT EXISTS discount_value      DECIMAL(15, 2) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS max_discount_amount DECIMAL(15, 2),
    ADD COLUMN IF NOT EXISTS valid_days          VARCHAR(20),
    ADD COLUMN IF NOT EXISTS valid_time_from     TIME,
    ADD COLUMN IF NOT EXISTS valid_time_to       TIME;

CREATE TABLE IF NOT EXISTS promo_site (
    promo_id BIGINT  NOT NULL REFERENCES promo(promo_id) ON DELETE CASCADE,
    site_id  INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    PRIMARY KEY (promo_id, site_id)
);

CREATE TABLE IF NOT EXISTS promo_item (
    promo_item_id BIGINT PRIMARY KEY,
    promo_id      BIGINT NOT NULL REFERENCES promo(promo_id) ON DELETE CASCADE,
    target_type   VARCHAR(20) NOT NULL CHECK (target_type IN ('SKU', 'BRAND', 'CATEGORY')),
    target_code   VARCHAR(100) NOT NULL,
    min_qty       DECIMAL(12, 3) NOT NULL DEFAULT 1,
    item_role     VARCHAR(15) NOT NULL DEFAULT 'TRIGGER' CHECK (item_role IN ('TRIGGER', 'REWARD'))
);

CREATE TABLE IF NOT EXISTS promo_tier (
    promo_tier_id  BIGINT PRIMARY KEY,
    promo_id       BIGINT NOT NULL REFERENCES promo(promo_id) ON DELETE CASCADE,
    min_qty        DECIMAL(12, 3) NOT NULL DEFAULT 1,
    customer_tier  VARCHAR(30) NOT NULL DEFAULT 'ALL',
    discount_type  VARCHAR(15) NOT NULL DEFAULT 'RATE',
    discount_value DECIMAL(15, 2) NOT NULL DEFAULT 0
);

-- Update sample promos with rule details
UPDATE promo SET priority = 10, is_combinable = TRUE, discount_type = 'RATE', discount_value = 10.00, max_discount_amount = 500000.00 WHERE promo_id = 1;
UPDATE promo SET priority = 20, is_combinable = FALSE, min_tx_amount = 2000000.00, discount_type = 'VALUE', discount_value = 100000.00 WHERE promo_id = 2;
UPDATE promo SET priority = 30, is_combinable = FALSE, discount_type = 'FREE_ITEM', discount_value = 1.00, valid_days = '1,2,3,4,5,6,7' WHERE promo_id = 3;
UPDATE promo SET priority = 40, is_combinable = FALSE, discount_type = 'VALUE', discount_value = 300000.00 WHERE promo_id = 4;

-- Sample promo_site (Promo 1 di JKT01 & JKT02; Promo 2 nasional/kosong)
INSERT INTO promo_site (promo_id, site_id)
SELECT v.promo_id, v.site_id
FROM (VALUES (1, 1), (1, 2), (3, 1)) AS v(promo_id, site_id)
WHERE EXISTS (SELECT 1 FROM promo p WHERE p.promo_id = v.promo_id)
  AND EXISTS (SELECT 1 FROM site s WHERE s.site_id = v.site_id)
ON CONFLICT (promo_id, site_id) DO NOTHING;

-- Sample promo_item
INSERT INTO promo_item (promo_item_id, promo_id, target_type, target_code, min_qty, item_role)
SELECT v.promo_item_id, v.promo_id, v.target_type, v.target_code, v.min_qty, v.item_role
FROM (VALUES
    (1, 1, 'CATEGORY', 'SEPATU', 1.000, 'TRIGGER'),
    (2, 3, 'CATEGORY', 'SANDAL', 2.000, 'TRIGGER'),
    (3, 3, 'SKU', 'GEOX-SD-001', 1.000, 'REWARD'),
    (4, 4, 'SKU', 'GEOX-SP-001', 1.000, 'TRIGGER'),
    (5, 4, 'SKU', 'GEOX-TS-001', 1.000, 'TRIGGER')
) AS v(promo_item_id, promo_id, target_type, target_code, min_qty, item_role)
WHERE EXISTS (SELECT 1 FROM promo p WHERE p.promo_id = v.promo_id)
ON CONFLICT (promo_item_id) DO NOTHING;

-- Sample promo_tier
INSERT INTO promo_tier (promo_tier_id, promo_id, min_qty, customer_tier, discount_type, discount_value)
SELECT v.promo_tier_id, v.promo_id, v.min_qty, v.customer_tier, v.discount_type, v.discount_value
FROM (VALUES
    (1, 1, 1.000, 'ALL', 'RATE', 10.00),
    (2, 1, 2.000, 'VIP', 'RATE', 15.00)
) AS v(promo_tier_id, promo_id, min_qty, customer_tier, discount_type, discount_value)
WHERE EXISTS (SELECT 1 FROM promo p WHERE p.promo_id = v.promo_id)
ON CONFLICT (promo_tier_id) DO NOTHING;
