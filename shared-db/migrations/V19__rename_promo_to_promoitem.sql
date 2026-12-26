-- V19__rename_promo_to_promoitem.sql — Penyesuaian nama tabel promo* menjadi promoitem* & menu key 'promoitem' (persiapan pemisahan dengan promopayment)

-- 1. Rename tabel anak terlebih dahulu agar tidak bentrok nama, lalu rename tabel utama promo -> promoitem
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'promo_item') THEN
        ALTER TABLE promo_item RENAME TO promoitem_target;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'promo_brand') THEN
        ALTER TABLE promo_brand RENAME TO promoitem_brand;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'promo_site') THEN
        ALTER TABLE promo_site RENAME TO promoitem_site;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'promo_tier') THEN
        ALTER TABLE promo_tier RENAME TO promoitem_tier;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'promo') THEN
        ALTER TABLE promo RENAME TO promoitem;
    END IF;
END $$;

-- 2. Selaraskan nama kolom primary/foreign key pada keluarga tabel promoitem*
--    Catatan: kolom sales_tx_item.promo_id dipertahankan namanya demi backward compatibility kontrak sync OpenAPI,
--    dan FK-nya otomatis menunjuk ke promoitem(promoitem_id) di katalog PostgreSQL tanpa memutasi baris sales_tx_item.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem' AND column_name = 'promo_id') THEN
        ALTER TABLE promoitem RENAME COLUMN promo_id TO promoitem_id;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem' AND column_name = 'promo_code') THEN
        ALTER TABLE promoitem RENAME COLUMN promo_code TO promoitem_code;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem' AND column_name = 'promo_name') THEN
        ALTER TABLE promoitem RENAME COLUMN promo_name TO promoitem_name;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem' AND column_name = 'promo_type') THEN
        ALTER TABLE promoitem RENAME COLUMN promo_type TO promoitem_type;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem_brand' AND column_name = 'promo_id') THEN
        ALTER TABLE promoitem_brand RENAME COLUMN promo_id TO promoitem_id;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem_site' AND column_name = 'promo_id') THEN
        ALTER TABLE promoitem_site RENAME COLUMN promo_id TO promoitem_id;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem_target' AND column_name = 'promo_item_id') THEN
        ALTER TABLE promoitem_target RENAME COLUMN promo_item_id TO promoitem_target_id;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem_target' AND column_name = 'promo_id') THEN
        ALTER TABLE promoitem_target RENAME COLUMN promo_id TO promoitem_id;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem_tier' AND column_name = 'promo_tier_id') THEN
        ALTER TABLE promoitem_tier RENAME COLUMN promo_tier_id TO promoitem_tier_id;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'public' AND table_name = 'promoitem_tier' AND column_name = 'promo_id') THEN
        ALTER TABLE promoitem_tier RENAME COLUMN promo_id TO promoitem_id;
    END IF;
END $$;

ALTER INDEX IF EXISTS idx_promo_partner_id RENAME TO idx_promoitem_partner_id;
ALTER INDEX IF EXISTS idx_promo_brand_brand_id RENAME TO idx_promoitem_brand_brand_id;

-- 3. Perbarui menu_key di role_menu dari 'promo' menjadi 'promoitem'
INSERT INTO role_menu (role_id, menu_key)
SELECT role_id, 'promoitem'
FROM role_menu
WHERE menu_key = 'promo'
ON CONFLICT (role_id, menu_key) DO NOTHING;

DELETE FROM role_menu WHERE menu_key = 'promo';
