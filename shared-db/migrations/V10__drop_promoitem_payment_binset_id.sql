-- Hapus kolom binset_id dari promoitem_payment jika sudah terlanjur dibuat
ALTER TABLE IF EXISTS promoitem_payment
    DROP COLUMN IF EXISTS binset_id;
