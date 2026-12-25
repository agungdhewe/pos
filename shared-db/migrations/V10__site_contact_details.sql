-- V10__site_contact_details.sql — Tambahan informasi identitas & kontak pada tabel site

ALTER TABLE site
    ADD COLUMN IF NOT EXISTS site_title   VARCHAR(150),
    ADD COLUMN IF NOT EXISTS site_address VARCHAR(500),
    ADD COLUMN IF NOT EXISTS site_phone   VARCHAR(30),
    ADD COLUMN IF NOT EXISTS site_email   VARCHAR(100);

-- Isi data awal contoh untuk cabang existing apabila masih kosong
UPDATE site SET
    site_title   = COALESCE(site_title, 'METRO Department Store - Pondok Indah Mall'),
    site_address = COALESCE(site_address, 'Pondok Indah Mall 1 Lt. 1-2, Jl. Metro Pondok Indah, Jakarta Selatan 12310'),
    site_phone   = COALESCE(site_phone, '021-7506750'),
    site_email   = COALESCE(site_email, 'pim@metroindonesia.com')
WHERE site_id = 1;

UPDATE site SET
    site_title   = COALESCE(site_title, 'METRO Department Store - Gandaria City'),
    site_address = COALESCE(site_address, 'Gandaria City Mall Lt. UG-1, Jl. Sultan Iskandar Muda, Jakarta Selatan 12240'),
    site_phone   = COALESCE(site_phone, '021-29053100'),
    site_email   = COALESCE(site_email, 'gandaria@metroindonesia.com')
WHERE site_id = 2;

UPDATE site SET
    site_title   = COALESCE(site_title, 'METRO Department Store - Trans Studio Mall Bandung'),
    site_address = COALESCE(site_address, 'Trans Studio Mall Bandung Lt. GF-1, Jl. Gatot Subroto No. 289, Bandung 40273'),
    site_phone   = COALESCE(site_phone, '022-87341700'),
    site_email   = COALESCE(site_email, 'tsm.bandung@metroindonesia.com')
WHERE site_id = 3;

UPDATE site SET
    site_title   = COALESCE(site_title, 'METRO Department Store - Ciputra World / Tunjungan Surabaya'),
    site_address = COALESCE(site_address, 'Tunjungan Plaza Lt. 1-3, Jl. Basuki Rahmat No. 8-12, Surabaya 60261'),
    site_phone   = COALESCE(site_phone, '031-51200100'),
    site_email   = COALESCE(site_email, 'surabaya@metroindonesia.com')
WHERE site_id = 4;

UPDATE site SET
    site_title   = COALESCE(site_title, 'METRO Department Store - Plaza Senayan'),
    site_address = COALESCE(site_address, 'Plaza Senayan Lt. 1-3, Jl. Asia Afrika No. 8, Jakarta Pusat 10270'),
    site_phone   = COALESCE(site_phone, '021-5725353'),
    site_email   = COALESCE(site_email, 'plazasenayan@metroindonesia.com')
WHERE site_id = 5;

UPDATE site SET
    site_title   = COALESCE(site_title, 'METRO Department Store - ' || site_name),
    site_address = COALESCE(site_address, site_name || ', Indonesia'),
    site_phone   = COALESCE(site_phone, '021-1500123'),
    site_email   = COALESCE(site_email, LOWER(site_code) || '@metroindonesia.com')
WHERE site_title IS NULL AND site_address IS NULL AND site_phone IS NULL AND site_email IS NULL;
