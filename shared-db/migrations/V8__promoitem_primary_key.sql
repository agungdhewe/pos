-- Menambahkan Primary Key pada tabel promoitem dan tabel turunannya yang terlewat di migrasi awal
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'promoitem'::regclass
          AND contype = 'p'
    ) THEN
        ALTER TABLE promoitem
            ADD CONSTRAINT promoitem_pkey PRIMARY KEY (promoitem_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'promoitem_target'::regclass
          AND contype = 'p'
    ) THEN
        ALTER TABLE promoitem_target
            ADD CONSTRAINT promoitem_target_pkey PRIMARY KEY (promoitem_target_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'promoitem_site'::regclass
          AND contype = 'p'
    ) THEN
        ALTER TABLE promoitem_site
            ADD CONSTRAINT promoitem_site_pkey PRIMARY KEY (promoitem_id, site_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'promoitem_tier'::regclass
          AND contype = 'p'
    ) THEN
        ALTER TABLE promoitem_tier
            ADD CONSTRAINT promoitem_tier_pkey PRIMARY KEY (promoitem_tier_id);
    END IF;
END $$;
