-- ============================================================================
-- V4: Satu Pintu Rule Item Promo di promoitem_target (Opsi B)
--     - Hapus tabel duplikat promoitem_brand
--     - Hapus target_type = 'UNIT' (sudah diwakili promoitem.unit_id)
-- ============================================================================

-- 1. Hapus baris target_type = 'UNIT' yang sudah diwakili promoitem.unit_id
DELETE FROM promoitem_target
WHERE target_type = 'UNIT';

-- 2. Migrasikan baris promoitem_brand (jika ada & belum tercatat di promoitem_target)
DO $$
DECLARE
    v_next_id BIGINT;
    r RECORD;
BEGIN
    SELECT COALESCE(MAX(promoitem_target_id), 0) INTO v_next_id FROM promoitem_target;

    FOR r IN
        SELECT pb.promoitem_id, b.brand_code
        FROM promoitem_brand pb
        JOIN brand b ON b.brand_id = pb.brand_id
        WHERE NOT EXISTS (
            SELECT 1
            FROM promoitem_target pt
            WHERE pt.promoitem_id = pb.promoitem_id
              AND pt.target_type = 'BRAND'
              AND UPPER(pt.target_code) = UPPER(b.brand_code)
              AND pt.item_role = 'TRIGGER'
        )
        ORDER BY pb.promoitem_id, pb.brand_id
    LOOP
        v_next_id := v_next_id + 1;
        INSERT INTO promoitem_target (promoitem_target_id, promoitem_id, target_type, target_code, min_qty, item_role)
        VALUES (v_next_id, r.promoitem_id, 'BRAND', r.brand_code, 1.000, 'TRIGGER');
    END LOOP;
END $$;

-- 3. Perbarui constraint target_type tanpa 'UNIT'
ALTER TABLE promoitem_target
    DROP CONSTRAINT IF EXISTS promoitem_target_target_type_check;

ALTER TABLE promoitem_target
    ADD CONSTRAINT promoitem_target_target_type_check
        CHECK (target_type IN ('BRAND', 'GROUP', 'CATEGORY', 'SEASON', 'PRODUCT', 'SKU'));

COMMENT ON COLUMN promoitem_target.target_type IS 'Tipe target promo satu pintu (BRAND, GROUP, CATEGORY, SEASON, PRODUCT, SKU).';

-- 4. Hapus tabel duplikat promoitem_brand
DROP TABLE IF EXISTS promoitem_brand;
