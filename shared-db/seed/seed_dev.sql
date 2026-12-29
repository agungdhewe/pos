-- seed_dev.sql — Sample development data for Enterprise POS System (PostgreSQL 18)
-- Dataset skala menengah-besar: 6 Unit Bisnis, 6 Partner, 60 Brand, 15 Site, 22 Terminal, 13 User, 16 Salesperson, 28+ SKU, 12 Promo

BEGIN;

-- ============================================================================
-- 0a. Partners (6 Partner Pemilik SKU Konsinyasi: 5 Aktif, 1 Nonaktif)
-- ============================================================================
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

-- ============================================================================
-- 0b. Units (6 Unit Bisnis: 5 Aktif, 1 Nonaktif)
-- ============================================================================
INSERT INTO unit (unit_id, unit_code, unit_name, description, is_active, sync_version) VALUES
(1, 'FSH', 'Metro Fashion & Footwear', 'Unit bisnis sepatu, sandal, tas, dan pakaian fashion dewasa utama', TRUE, 1),
(2, 'LFS', 'Metro Lifestyle & Travel', 'Unit bisnis koper, tas travel, jam tangan, kacamata, dan aksesoris gaya hidup', TRUE, 2),
(3, 'OUT', 'Metro Outlet Clearance', 'Unit bisnis khusus bazaar musiman dan clearance outlet', FALSE, 3),
(4, 'BTY', 'Metro Beauty & Fragrance', 'Unit bisnis kosmetik, perawatan kulit (skincare), dan parfum premium', TRUE, 4),
(5, 'KDS', 'Metro Kids & Toys', 'Unit bisnis pakaian anak, perlengkapan bayi, dan mainan edukasi', TRUE, 5),
(6, 'HME', 'Metro Home & Living', 'Unit bisnis perlengkapan rumah tangga, matras/bedding, dan peralatan dapur', TRUE, 6)
ON CONFLICT (unit_id) DO UPDATE
SET unit_code    = EXCLUDED.unit_code,
    unit_name    = EXCLUDED.unit_name,
    description  = EXCLUDED.description,
    is_active    = EXCLUDED.is_active,
    updated_at   = CURRENT_TIMESTAMP;

-- ============================================================================
-- 1. Brands (60 Brand — 1 Brand mereferensi ke 1 Unit; mencakup Reguler & Consignment)
-- ============================================================================
INSERT INTO brand (brand_id, brand_code, brand_name, unit_id, is_consignment, partner_id, is_active) VALUES
-- Unit 1: FSH (18 Brand: 101..118)
(101, 'GEOX', 'GEOX', 1, FALSE, NULL, TRUE),
(102, 'CLARKS', 'Clarks Originals', 1, TRUE, 1, TRUE),
(103, 'ECCO', 'ECCO Shoes', 1, FALSE, NULL, TRUE),
(104, 'HUSHPUPPIES', 'Hush Puppies', 1, FALSE, NULL, TRUE),
(105, 'PEDRO', 'Pedro', 1, FALSE, NULL, TRUE),
(106, 'ALDO', 'ALDO', 1, FALSE, NULL, TRUE),
(107, 'CHARLESKEITH', 'Charles & Keith', 1, FALSE, NULL, TRUE),
(108, 'EVERBEST', 'Everbest', 1, FALSE, NULL, TRUE),
(109, 'BOCOROCCO', 'Bocorocco Italian Comfort', 1, TRUE, 1, TRUE),
(110, 'LACOSTE', 'Lacoste', 1, FALSE, NULL, TRUE),
(111, 'TOMMYHILFIGER', 'Tommy Hilfiger', 1, FALSE, NULL, TRUE),
(112, 'CALVINKLEIN', 'Calvin Klein', 1, FALSE, NULL, TRUE),
(113, 'LEVIS', 'Levi''s', 1, FALSE, NULL, TRUE),
(114, 'MARKS_SPENCER', 'Marks & Spencer', 1, FALSE, NULL, TRUE),
(115, 'GUESS', 'GUESS', 1, FALSE, NULL, TRUE),
(116, 'FURLA', 'Furla', 1, TRUE, 1, TRUE),
(117, 'COACH', 'Coach New York', 1, TRUE, 1, TRUE),
(118, 'NINEWEST', 'Nine West', 1, FALSE, NULL, FALSE),

-- Unit 2: LFS (12 Brand: 201..212)
(201, 'SAMSONITE', 'Samsonite Travel', 2, FALSE, NULL, TRUE),
(202, 'AMERICANTOUR', 'American Tourister', 2, FALSE, NULL, TRUE),
(203, 'DELSEY', 'Delsey Paris', 2, FALSE, NULL, TRUE),
(204, 'TUMI', 'TUMI', 2, TRUE, 3, TRUE),
(205, 'LOJEL', 'LOJEL', 2, FALSE, NULL, TRUE),
(206, 'THULE', 'Thule Sweden', 2, FALSE, NULL, TRUE),
(207, 'VICTORINOX', 'Victorinox Swiss', 2, FALSE, NULL, TRUE),
(208, 'FOSSIL', 'Fossil', 2, FALSE, NULL, TRUE),
(209, 'SEIKO', 'Seiko Watches', 2, TRUE, 3, TRUE),
(210, 'CASIO', 'Casio & G-Shock', 2, FALSE, NULL, TRUE),
(211, 'RAYBAN', 'Ray-Ban Eyewear', 2, FALSE, NULL, TRUE),
(212, 'SWATCH', 'Swatch Swiss', 2, FALSE, NULL, FALSE),

-- Unit 3: OUT (3 Brand: 301..303)
(301, 'METRO_BASIC', 'Metro Everyday Basics', 3, FALSE, NULL, TRUE),
(302, 'URBAN_CLEAR', 'Urban Clearance Collection', 3, TRUE, 6, TRUE),
(303, 'BAZAAR_LINE', 'Metro Seasonal Bazaar', 3, FALSE, NULL, FALSE),

-- Unit 4: BTY (10 Brand: 401..410)
(401, 'LANCOME', 'Lancome Paris', 4, FALSE, NULL, TRUE),
(402, 'ESTEELAUDER', 'Estee Lauder', 4, FALSE, NULL, TRUE),
(403, 'CLINIQUE', 'Clinique', 4, FALSE, NULL, TRUE),
(404, 'SHISEIDO', 'Shiseido Tokyo', 4, FALSE, NULL, TRUE),
(405, 'SKII', 'SK-II', 4, TRUE, 2, TRUE),
(406, 'KIEHLS', 'Kiehl''s Since 1851', 4, FALSE, NULL, TRUE),
(407, 'YSL_BEAUTY', 'YSL Beauty', 4, FALSE, NULL, TRUE),
(408, 'DIOR_BEAUTY', 'Dior Beauty & Parfums', 4, TRUE, 2, TRUE),
(409, 'LOCCITANE', 'L''Occitane en Provence', 4, FALSE, NULL, TRUE),
(410, 'BODYSHOP', 'The Body Shop', 4, FALSE, NULL, FALSE),

-- Unit 5: KDS (9 Brand: 501..509)
(501, 'LEGO', 'LEGO', 5, FALSE, NULL, TRUE),
(502, 'MOTHERCARE', 'Mothercare', 5, TRUE, 4, TRUE),
(503, 'CARTERS', 'Carter''s Baby', 5, FALSE, NULL, TRUE),
(504, 'OSHKOSH', 'OshKosh B''gosh', 5, FALSE, NULL, TRUE),
(505, 'HOTWHEELS', 'Hot Wheels', 5, FALSE, NULL, TRUE),
(506, 'BARBIE', 'Barbie Mattel', 5, FALSE, NULL, TRUE),
(507, 'FISHERPRICE', 'Fisher-Price', 5, FALSE, NULL, TRUE),
(508, 'PIGEON', 'Pigeon Baby', 5, TRUE, 4, TRUE),
(509, 'SMIGGLE', 'Smiggle', 5, FALSE, NULL, TRUE),

-- Unit 6: HME (8 Brand: 601..608)
(601, 'KINGKOIL', 'King Koil Bedding', 6, TRUE, 5, TRUE),
(602, 'SERTA', 'Serta Mattress', 6, FALSE, NULL, TRUE),
(603, 'AKEMI', 'Akemi Home', 6, FALSE, NULL, TRUE),
(604, 'ZWILLING', 'Zwilling J.A. Henckels', 6, FALSE, NULL, TRUE),
(605, 'TEFAL', 'Tefal Cookware', 6, FALSE, NULL, TRUE),
(606, 'LOCKNLOCK', 'LocknLock', 6, FALSE, NULL, TRUE),
(607, 'CORELLE', 'Corelle Brands', 6, FALSE, NULL, TRUE),
(608, 'NESPRESSO', 'Nespresso', 6, TRUE, 5, TRUE)
ON CONFLICT (brand_id) DO UPDATE
SET brand_code     = EXCLUDED.brand_code,
    brand_name     = EXCLUDED.brand_name,
    unit_id        = EXCLUDED.unit_id,
    is_consignment = EXCLUDED.is_consignment,
    partner_id     = EXCLUDED.partner_id,
    is_active      = EXCLUDED.is_active;

-- ============================================================================
-- 2a. Site Types & Site Grades
-- ============================================================================
INSERT INTO sitetype (sitetype_id, sitetype_name) VALUES
(1, 'Main Store'),
(2, 'Temporary Store'),
(3, 'Bazar'),
(4, 'Staffsale')
ON CONFLICT (sitetype_id) DO UPDATE
SET sitetype_name = EXCLUDED.sitetype_name;

INSERT INTO sitegrade (sitegrade_id, sitegrade_name) VALUES
(1, 'A'),
(2, 'B'),
(3, 'C')
ON CONFLICT (sitegrade_id) DO UPDATE
SET sitegrade_name = EXCLUDED.sitegrade_name;

-- ============================================================================
-- 2b. Sites (15 Site: 14 Aktif, 1 Nonaktif)
--     Setiap Site mempunyai 1 sitetype_id, 1 sitegrade_id, >= 1 Unit (site_unit),
--     dan opsional daftar Brand (site_brand; kosong = semua brand di unit terpilih)
-- ============================================================================
INSERT INTO site (site_id, site_code, site_name, site_title, site_address, site_phone, site_email, sitetype_id, sitegrade_id, is_active, sync_version) VALUES
(1,  'JKT01', 'Metro Pondok Indah Mall',        'METRO Department Store - Pondok Indah Mall',     'Pondok Indah Mall 1 Lt. 1-2, Jl. Metro Pondok Indah, Jakarta Selatan 12310',     '021-7506750',  'pim@metroindonesia.com',          1, 1, TRUE,  1),
(2,  'JKT02', 'Metro Gandaria City',            'METRO Department Store - Gandaria City',         'Gandaria City Mall Lt. UG-1, Jl. Sultan Iskandar Muda, Jakarta Selatan 12240',   '021-29053100', 'gandaria@metroindonesia.com',     1, 1, TRUE,  2),
(3,  'BDG01', 'Metro Trans Studio Bandung',     'METRO Department Store - Trans Studio Bandung',  'Trans Studio Mall Bandung Lt. GF-1, Jl. Gatot Subroto No. 289, Bandung 40273',   '022-87341700', 'tsm.bandung@metroindonesia.com',  1, 2, TRUE,  3),
(4,  'SBY01', 'Metro Tunjungan Plaza Surabaya', 'METRO Department Store - Tunjungan Surabaya',    'Tunjungan Plaza Lt. 1-3, Jl. Basuki Rahmat No. 8-12, Surabaya 60261',            '031-51200100', 'surabaya@metroindonesia.com',     1, 1, TRUE,  4),
(5,  'JKT03', 'Metro Plaza Senayan',            'METRO Department Store - Plaza Senayan',         'Plaza Senayan Lt. 1-3, Jl. Asia Afrika No. 8, Jakarta Pusat 10270',              '021-5725353',  'plazasenayan@metroindonesia.com', 1, 1, TRUE,  5),
(6,  'JKT04', 'Metro Puri Indah Mall',          'METRO Department Store - Puri Indah Mall',       'Puri Indah Mall Lt. GF-1, Jl. Puri Agung, Jakarta Barat 11610',                  '021-5822555',  'puriindah@metroindonesia.com',    1, 2, TRUE,  6),
(7,  'JKT05', 'Metro Mall Taman Anggrek',       'METRO Department Store - Mall Taman Anggrek',    'Mall Taman Anggrek Lt. 1-2, Jl. Letjen S. Parman Kav. 21, Jakarta Barat 11470',  '021-5639300',  'tamananggrek@metroindonesia.com', 1, 2, TRUE,  7),
(8,  'DPK01', 'Metro Margocity Depok',          'METRO Department Store - Margocity Depok',       'Margocity Mall Lt. GF-1, Jl. Margonda Raya No. 358, Depok 16424',                '021-78870888', 'margocity@metroindonesia.com',    1, 3, TRUE,  8),
(9,  'TGR01', 'Metro Bintaro Jaya Xchange',     'METRO Department Store - Bintaro Xchange',       'Bintaro Jaya Xchange Mall Lt. UG-1, Blvd. Bintaro Jaya, Tangerang Selatan 15227','021-29864800', 'bintaro@metroindonesia.com',      1, 2, TRUE,  9),
(10, 'BGR01', 'Metro Botani Square Bogor',      'METRO Department Store - Botani Square Bogor',   'Botani Square Lt. 1-2, Jl. Raya Pajajaran, Bogor 16127',                         '0251-8400700', 'bogor@metroindonesia.com',        1, 3, TRUE,  10),
(11, 'SMG01', 'Metro Ciputra Mall Semarang',    'METRO Department Store - Ciputra Semarang',      'Mal Ciputra Semarang Lt. 1-2, Jl. Simpang Lima No. 1, Semarang 50134',           '024-8413600',  'semarang@metroindonesia.com',     1, 3, TRUE,  11),
(12, 'SOL01', 'Metro The Park Solo',            'METRO Temporary Store - The Park Solo',          'The Park Mall Solo Baru Lt. GF-1, Jl. Ir. Soekarno, Sukoharjo 57552',            '0271-7891200', 'solo@metroindonesia.com',         2, 3, TRUE,  12),
(13, 'MKS01', 'Metro Trans Studio Makassar',    'METRO Department Store - Trans Studio Makassar', 'Trans Studio Mall Makassar Lt. GF-1, Jl. HM Dg. Patompo, Makassar 90224',        '0411-8117100', 'makassar@metroindonesia.com',     1, 2, TRUE,  13),
(14, 'MDN01', 'Metro Centre Point Medan',       'METRO Department Store - Centre Point Medan',    'Mall Centre Point Lt. GF-2, Jl. Jawa No. 8, Medan 20231',                        '061-80510500', 'medan@metroindonesia.com',        1, 1, TRUE,  14),
(15, 'BTM01', 'Metro Mega Mall Batam',          'METRO Seasonal Bazaar - Mega Mall Batam',        'Mega Mall Batam Centre Lt. GF, Jl. Engku Putri No. 1, Batam 29461',              '0778-4701500', 'batam@metroindonesia.com',        3, 3, FALSE, 15)
ON CONFLICT (site_id) DO UPDATE
SET site_code    = EXCLUDED.site_code,
    site_name    = EXCLUDED.site_name,
    site_title   = EXCLUDED.site_title,
    site_address = EXCLUDED.site_address,
    site_phone   = EXCLUDED.site_phone,
    site_email   = EXCLUDED.site_email,
    sitetype_id  = EXCLUDED.sitetype_id,
    sitegrade_id = EXCLUDED.sitegrade_id,
    is_active    = EXCLUDED.is_active,
    updated_at   = CURRENT_TIMESTAMP;

-- Relasi site_unit untuk 15 Site
INSERT INTO site_unit (site_id, unit_id) VALUES
-- 1. JKT01 (Flagship 5 Unit, site_brand kosong -> semua 57 brand dari Unit 1,2,4,5,6)
(1, 1), (1, 2), (1, 4), (1, 5), (1, 6),
-- 2. JKT02 (3 Unit: Fashion, Travel, Beauty; site_brand spesifik 12 brand)
(2, 1), (2, 2), (2, 4),
-- 3. BDG01 (2 Unit: Fashion, Kids; site_brand spesifik 8 brand)
(3, 1), (3, 5),
-- 4. SBY01 (3 Unit: Travel, Beauty, Home; site_brand kosong -> semua 30 brand Unit 2,4,6)
(4, 2), (4, 4), (4, 6),
-- 5. JKT03 Plaza Senayan (Flagship 4 Unit: Fashion, Travel, Beauty, Home; site_brand kosong -> semua 48 brand)
(5, 1), (5, 2), (5, 4), (5, 6),
-- 6. JKT04 Puri Indah (3 Unit: Fashion, Kids, Home; site_brand kosong -> semua 35 brand)
(6, 1), (6, 5), (6, 6),
-- 7. JKT05 Taman Anggrek (2 Unit: Fashion, Travel; site_brand spesifik 10 brand)
(7, 1), (7, 2),
-- 8. DPK01 Margocity Depok (2 Unit: Fashion, Kids; site_brand kosong -> semua 27 brand)
(8, 1), (8, 5),
-- 9. TGR01 Bintaro Xchange (3 Unit: Fashion, Travel, Kids; site_brand spesifik 11 brand)
(9, 1), (9, 2), (9, 5),
-- 10. BGR01 Botani Square Bogor (2 Unit: Fashion, Home; site_brand spesifik 7 brand)
(10, 1), (10, 6),
-- 11. SMG01 Ciputra Semarang (2 Unit: Fashion, Beauty; site_brand spesifik 8 brand)
(11, 1), (11, 4),
-- 12. SOL01 The Park Solo (2 Unit: Fashion, Kids; site_brand spesifik 6 brand)
(12, 1), (12, 5),
-- 13. MKS01 Trans Studio Makassar (3 Unit: Fashion, Travel, Beauty; site_brand kosong -> semua 40 brand)
(13, 1), (13, 2), (13, 4),
-- 14. MDN01 Centre Point Medan (4 Unit: Fashion, Travel, Beauty, Home; site_brand spesifik 14 brand)
(14, 1), (14, 2), (14, 4), (14, 6),
-- 15. BTM01 Mega Mall Batam - Nonaktif (2 Unit: Fashion, Outlet; site_brand kosong -> semua 21 brand)
(15, 1), (15, 3)
ON CONFLICT (site_id, unit_id) DO NOTHING;

-- Relasi site_brand (Hanya diisi untuk site mode Brand Spesifik: Site 2, 3, 7, 9, 10, 11, 12, 14)
-- Site 1, 4, 5, 6, 8, 13, 15 sengaja dikosongkan agar mewakili aturan "otomatis semua brand pada unit terpilih"
INSERT INTO site_brand (site_id, brand_id) VALUES
-- Site 2 (JKT02): 12 Brand pilihan dari Unit 1, 2, 4
(2, 101), (2, 103), (2, 105), (2, 107), (2, 110), (2, 117),
(2, 201), (2, 204), (2, 208),
(2, 401), (2, 402), (2, 408),
-- Site 3 (BDG01): 8 Brand pilihan dari Unit 1, 5
(3, 101), (3, 102), (3, 104), (3, 106), (3, 113),
(3, 501), (3, 502), (3, 505),
-- Site 7 (JKT05): 10 Brand pilihan dari Unit 1, 2
(7, 101), (7, 102), (7, 104), (7, 108), (7, 111), (7, 114),
(7, 201), (7, 202), (7, 209), (7, 210),
-- Site 9 (TGR01): 11 Brand pilihan dari Unit 1, 2, 5
(9, 102), (9, 104), (9, 107), (9, 110), (9, 113),
(9, 202), (9, 205), (9, 210),
(9, 501), (9, 503), (9, 509),
-- Site 10 (BGR01): 7 Brand pilihan dari Unit 1, 6
(10, 104), (10, 108), (10, 113), (10, 115),
(10, 603), (10, 605), (10, 606),
-- Site 11 (SMG01): 8 Brand pilihan dari Unit 1, 4
(11, 101), (11, 105), (11, 109), (11, 112), (11, 116),
(11, 401), (11, 404), (11, 409),
-- Site 12 (SOL01): 6 Brand pilihan dari Unit 1, 5
(12, 104), (12, 107), (12, 113),
(12, 501), (12, 505), (12, 508),
-- Site 14 (MDN01): 14 Brand pilihan dari Unit 1, 2, 4, 6
(14, 101), (14, 103), (14, 105), (14, 110), (14, 111), (14, 117),
(14, 201), (14, 204), (14, 211),
(14, 401), (14, 405), (14, 407),
(14, 601), (14, 608)
ON CONFLICT (site_id, brand_id) DO NOTHING;

-- ============================================================================
-- 3. Terminals & Terminal Status (22 Terminal tersebar di 15 Site)
-- ============================================================================
INSERT INTO terminal (terminal_id, terminal_code, site_id, terminal_name, is_active) VALUES
(1,  'T01', 1,  'Kasir Utama 1 - Pondok Indah', TRUE),
(2,  'T02', 1,  'Kasir Utama 2 - Pondok Indah', TRUE),
(3,  'T03', 2,  'Kasir Utama 1 - Gandaria City', TRUE),
(4,  'T04', 3,  'Kasir Utama 1 - Trans Studio Bandung', TRUE),
(5,  'T05', 2,  'Kasir Beauty 2 - Gandaria City', TRUE),
(6,  'T06', 4,  'Kasir Utama 1 - Tunjungan Plaza', TRUE),
(7,  'T07', 4,  'Kasir Home 2 - Tunjungan Plaza', TRUE),
(8,  'T08', 5,  'Kasir Utama 1 - Plaza Senayan', TRUE),
(9,  'T09', 5,  'Kasir Luxury 2 - Plaza Senayan', TRUE),
(10, 'T10', 6,  'Kasir Utama 1 - Puri Indah', TRUE),
(11, 'T11', 6,  'Kasir Kids 2 - Puri Indah', TRUE),
(12, 'T12', 7,  'Kasir Utama 1 - Taman Anggrek', TRUE),
(13, 'T13', 8,  'Kasir Utama 1 - Margocity Depok', TRUE),
(14, 'T14', 9,  'Kasir Utama 1 - Bintaro Xchange', TRUE),
(15, 'T15', 10, 'Kasir Utama 1 - Botani Bogor', TRUE),
(16, 'T16', 11, 'Kasir Utama 1 - Ciputra Semarang', TRUE),
(17, 'T17', 12, 'Kasir Utama 1 - The Park Solo', TRUE),
(18, 'T18', 13, 'Kasir Utama 1 - Trans Studio Makassar', TRUE),
(19, 'T19', 13, 'Kasir Beauty 2 - Trans Studio Makassar', TRUE),
(20, 'T20', 14, 'Kasir Utama 1 - Centre Point Medan', TRUE),
(21, 'T21', 14, 'Kasir Travel 2 - Centre Point Medan', TRUE),
(22, 'T22', 15, 'Kasir Utama 1 - Mega Mall Batam', FALSE)
ON CONFLICT (terminal_id) DO UPDATE
SET terminal_code = EXCLUDED.terminal_code,
    site_id       = EXCLUDED.site_id,
    terminal_name = EXCLUDED.terminal_name,
    is_active     = EXCLUDED.is_active;

INSERT INTO terminal_status (terminal_id, last_seen_at, last_sync_at, pos_version) VALUES
(1,  CURRENT_TIMESTAMP - INTERVAL '1 minute',   CURRENT_TIMESTAMP - INTERVAL '2 minutes',  '1.0.0'),
(2,  CURRENT_TIMESTAMP - INTERVAL '30 seconds', CURRENT_TIMESTAMP - INTERVAL '1 minute',   '1.0.0'),
(3,  CURRENT_TIMESTAMP - INTERVAL '2 minutes',  CURRENT_TIMESTAMP - INTERVAL '3 minutes',  '1.0.0'),
(4,  CURRENT_TIMESTAMP - INTERVAL '3 hours',    CURRENT_TIMESTAMP - INTERVAL '3 hours',    '0.9.9'),
(5,  CURRENT_TIMESTAMP - INTERVAL '4 minutes',  CURRENT_TIMESTAMP - INTERVAL '5 minutes',  '1.0.0'),
(6,  CURRENT_TIMESTAMP - INTERVAL '1 minute',   CURRENT_TIMESTAMP - INTERVAL '2 minutes',  '1.0.0'),
(7,  CURRENT_TIMESTAMP - INTERVAL '25 minutes', CURRENT_TIMESTAMP - INTERVAL '28 minutes', '1.0.0'),
(8,  CURRENT_TIMESTAMP - INTERVAL '45 seconds', CURRENT_TIMESTAMP - INTERVAL '1 minute',   '1.0.0'),
(9,  CURRENT_TIMESTAMP - INTERVAL '2 minutes',  CURRENT_TIMESTAMP - INTERVAL '4 minutes',  '1.0.0'),
(10, CURRENT_TIMESTAMP - INTERVAL '3 minutes',  CURRENT_TIMESTAMP - INTERVAL '6 minutes',  '1.0.0'),
(11, CURRENT_TIMESTAMP - INTERVAL '40 minutes', CURRENT_TIMESTAMP - INTERVAL '45 minutes', '1.0.0'),
(12, CURRENT_TIMESTAMP - INTERVAL '2 minutes',  CURRENT_TIMESTAMP - INTERVAL '3 minutes',  '1.0.0'),
(13, CURRENT_TIMESTAMP - INTERVAL '1 minute',   CURRENT_TIMESTAMP - INTERVAL '2 minutes',  '1.0.0'),
(14, CURRENT_TIMESTAMP - INTERVAL '3 minutes',  CURRENT_TIMESTAMP - INTERVAL '5 minutes',  '1.0.0'),
(15, CURRENT_TIMESTAMP - INTERVAL '90 minutes', CURRENT_TIMESTAMP - INTERVAL '95 minutes', '0.9.9'),
(16, CURRENT_TIMESTAMP - INTERVAL '2 minutes',  CURRENT_TIMESTAMP - INTERVAL '4 minutes',  '1.0.0'),
(17, CURRENT_TIMESTAMP - INTERVAL '4 minutes',  CURRENT_TIMESTAMP - INTERVAL '8 minutes',  '1.0.0'),
(18, CURRENT_TIMESTAMP - INTERVAL '1 minute',   CURRENT_TIMESTAMP - INTERVAL '2 minutes',  '1.0.0'),
(19, CURRENT_TIMESTAMP - INTERVAL '5 hours',    CURRENT_TIMESTAMP - INTERVAL '5 hours',    '0.9.8'),
(20, CURRENT_TIMESTAMP - INTERVAL '2 minutes',  CURRENT_TIMESTAMP - INTERVAL '3 minutes',  '1.0.0'),
(21, CURRENT_TIMESTAMP - INTERVAL '1 minute',   CURRENT_TIMESTAMP - INTERVAL '2 minutes',  '1.0.0'),
(22, CURRENT_TIMESTAMP - INTERVAL '30 days',    CURRENT_TIMESTAMP - INTERVAL '30 days',    '0.9.5')
ON CONFLICT (terminal_id) DO UPDATE
SET last_seen_at = EXCLUDED.last_seen_at,
    last_sync_at = EXCLUDED.last_sync_at,
    pos_version  = EXCLUDED.pos_version;

-- ============================================================================
-- 4. Payment Methods, Devices, Channels, Statuses & Roles
-- ============================================================================
INSERT INTO paymentmethod (paymentmethod_id, paymentmethod_code, paymentmethod_name, is_active) VALUES
(1, 'CASH', 'Tunai', TRUE),
(2, 'EDC_BCA', 'Kartu Debit/Kredit BCA', TRUE),
(3, 'EDC_MANDIRI', 'Kartu Debit/Kredit Mandiri', TRUE),
(4, 'QRIS', 'QRIS', TRUE),
(5, 'VOUCHER', 'Voucher Belanja', TRUE)
ON CONFLICT (paymentmethod_id) DO NOTHING;

INSERT INTO device (device_id, device_code, device_name, site_id, is_active) VALUES
(1,  'EDC-JKT01-01',  'EDC BCA Kasir 1 JKT01',      1, TRUE),
(2,  'EDC-JKT01-02',  'EDC Mandiri Kasir 2 JKT01',  1, TRUE),
(3,  'QRIS-JKT02-01', 'QRIS Dynamic JKT02',         2, TRUE),
(4,  'EDC-BDG01-01',  'EDC BCA Kasir 1 BDG01',      3,  2, TRUE),
(5,  'EDC-SBY01-01',  'EDC BCA Kasir 1 SBY01',      4,  2, TRUE),
(6,  'QRIS-SBY01-01', 'QRIS Dynamic SBY01',         4,  4, TRUE),
(7,  'EDC-JKT03-01',  'EDC BCA Kasir 1 JKT03',      5,  2, TRUE),
(8,  'EDC-JKT04-01',  'EDC Mandiri Kasir 1 JKT04',  6,  3, TRUE),
(9,  'EDC-JKT05-01',  'EDC BCA Kasir 1 JKT05',      7,  2, TRUE),
(10, 'QRIS-DPK01-01', 'QRIS Dynamic DPK01',         8,  4, TRUE),
(11, 'EDC-TGR01-01',  'EDC BCA Kasir 1 TGR01',      9,  2, TRUE),
(12, 'EDC-BGR01-01',  'EDC Mandiri Kasir 1 BGR01',  10, 3, TRUE),
(13, 'EDC-SMG01-01',  'EDC BCA Kasir 1 SMG01',      11, 2, TRUE),
(14, 'QRIS-SOL01-01', 'QRIS Dynamic SOL01',         12, 4, TRUE),
(15, 'EDC-MKS01-01',  'EDC BCA Kasir 1 MKS01',      13, 2, TRUE),
(16, 'EDC-MDN01-01',  'EDC Mandiri Kasir 1 MDN01',  14, 3, TRUE)
ON CONFLICT (device_id) DO NOTHING;

INSERT INTO binset (binset_id, binset_name, is_active) VALUES
(1, 'BCA Credit Card (Visa & Mastercard)', TRUE),
(2, 'BCA Debit / Paspor BCA', TRUE),
(3, 'Mandiri Credit Card', TRUE),
(4, 'Mandiri Debit', TRUE),
(5, 'BNI Credit & Debit Priority', TRUE),
(6, 'Promo Kartu Lama (Nonaktif)', FALSE)
ON CONFLICT (binset_id) DO UPDATE
SET binset_name = EXCLUDED.binset_name,
    is_active   = EXCLUDED.is_active;

INSERT INTO bin (binset_id, bin_number) VALUES
(1, '455633'), (1, '457503'), (1, '542168'), (1, '524096'),
(2, '518446'), (2, '526051'), (2, '601900'),
(3, '414931'), (3, '425859'), (3, '557338'), (3, '517839'),
(4, '409766'), (4, '461700'), (4, '603298'),
(5, '410505'), (5, '524324'), (5, '526422'),
(6, '400012'), (6, '510099')
ON CONFLICT (binset_id, bin_number) DO NOTHING;

INSERT INTO channel (channel_id, channel_code, channel_name) VALUES
(1, 'POS', 'Point of Sale'),
(2, 'ONLINE', 'E-Commerce')
ON CONFLICT (channel_id) DO NOTHING;

INSERT INTO txstatus (txstatus_id, txstatus_code, txstatus_name) VALUES
(1, 'PAID', 'Lunas'),
(2, 'VOID', 'Dibatalkan'),
(3, 'RETURN', 'Retur')
ON CONFLICT (txstatus_id) DO NOTHING;

INSERT INTO role (role_id, role_code, role_name, allow_web_login, allow_view_item_cost) VALUES
(1, 'ADMIN',        'Administrator', TRUE,  TRUE),
(2, 'SUPERVISOR',   'Supervisor',    TRUE,  FALSE),
(3, 'CASHIER',      'Kasir',         FALSE, FALSE),
(4, 'PARTNER',      'Partner',       TRUE,  FALSE),
(5, 'MANAGER',      'Manager',       TRUE,  TRUE),
(6, 'MANAGER-UNIT', 'Manager Unit',  TRUE,  TRUE),
(7, 'MERCHANDISER', 'Merchandiser',  TRUE,  TRUE),
(8, 'MARKETING',    'Marketing',     TRUE,  FALSE)
ON CONFLICT (role_id) DO UPDATE
SET role_code            = EXCLUDED.role_code,
    role_name            = EXCLUDED.role_name,
    allow_web_login      = EXCLUDED.allow_web_login,
    allow_view_item_cost = EXCLUDED.allow_view_item_cost;

INSERT INTO role_menu (role_id, menu_key)
SELECT 6, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'unit', 'partner', 'brand', 'sku',
    'site', 'terminal', 'salesperson', 'promoitem', 'sitePrice', 'report', 'auditLog',
    'customer', 'paymentmethod', 'device', 'shift', 'binset'
]) AS m
ON CONFLICT (role_id, menu_key) DO NOTHING;

INSERT INTO role_menu (role_id, menu_key)
SELECT 7, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'brand', 'sku', 'promoitem', 'sitePrice', 'report'
]) AS m
ON CONFLICT (role_id, menu_key) DO NOTHING;

-- ============================================================================
-- 5. Users (13 Pengguna: termasuk Role PARTNER), Multi-Unit (user_unit) & Multi-Site (user_site)
-- ============================================================================
INSERT INTO "user" (user_id, username, full_name, email, role_id, partner_id, password_hash, pin_hash, is_active) VALUES
(1,  'admin',          'Administrator Pusat',                 'admin@metroindonesia.com',     1, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', NULL, TRUE),
(2,  'spv01',          'Supervisor Area Jakarta',             'spv01@metroindonesia.com',     2, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(3,  'kasir01',        'Kasir Pondok Indah',                  'kasir01@metroindonesia.com',   3, NULL, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(4,  'spv02',          'Supervisor Lifestyle & East',         'spv02@metroindonesia.com',     2, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(5,  'spv03',          'Supervisor Jabar & Jateng',           'spv03@metroindonesia.com',     2, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(6,  'spv04',          'Supervisor Sumatera',                 'spv04@metroindonesia.com',     2, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(7,  'kasir02',        'Kasir Plaza Senayan',                 'kasir02@metroindonesia.com',   3, NULL, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(8,  'kasir03',        'Kasir Tunjungan Surabaya',            'kasir03@metroindonesia.com',   3, NULL, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(9,  'kasir04',        'Kasir Makassar',                      'kasir04@metroindonesia.com',   3, NULL, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(10, 'kasir_btm',      'Kasir Batam (Nonaktif)',              'kasir.btm@metroindonesia.com', 3, NULL, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', FALSE),
(11, 'partner_mode',   'PIC PT Mitra Mode Nusantara',         'pic@mitramode.co.id',          4, 1,    '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', NULL, TRUE),
(12, 'partner_beauty', 'PIC PT Kosmetik Prestige Indonesia',  'pic@kosmetikprestige.co.id',   4, 2,    '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', NULL, TRUE),
(13, 'partner_travel', 'PIC PT Koper & Gaya Hidup Prima',     'pic@koperprima.co.id',         4, 3,    '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', NULL, TRUE)
ON CONFLICT (user_id) DO UPDATE
SET role_id    = EXCLUDED.role_id,
    partner_id = EXCLUDED.partner_id,
    full_name  = EXCLUDED.full_name,
    email      = EXCLUDED.email,
    is_active  = EXCLUDED.is_active;

INSERT INTO user_unit (user_id, unit_id) VALUES
(1, 1), (1, 2), (1, 4), (1, 5), (1, 6),
(2, 1), (2, 2), (2, 4), (2, 5),
(3, 1), (3, 2),
(4, 2), (4, 4), (4, 6),
(5, 1), (5, 4), (5, 5), (5, 6),
(6, 1), (6, 2), (6, 4), (6, 6),
(7, 1), (7, 4),
(8, 2), (8, 4), (8, 6),
(9, 1), (9, 2), (9, 4),
(10, 1), (10, 3),
(11, 1),
(12, 4),
(13, 2)
ON CONFLICT (user_id, unit_id) DO NOTHING;

INSERT INTO user_site (user_id, site_id) VALUES
-- Admin Pusat mengelola seluruh 14 site aktif
(1, 1), (1, 2), (1, 3), (1, 4), (1, 5), (1, 6), (1, 7), (1, 8), (1, 9), (1, 10), (1, 11), (1, 12), (1, 13), (1, 14),
-- SPV Area Jakarta & Bodetabek
(2, 1), (2, 2), (2, 5), (2, 6), (2, 7), (2, 8), (2, 9),
-- Kasir Pondok Indah
(3, 1),
-- SPV Lifestyle & East Indonesia (Surabaya & Makassar)
(4, 1), (4, 4), (4, 5), (4, 13),
-- SPV Jabar & Jateng (Bandung, Bogor, Semarang, Solo)
(5, 3), (5, 10), (5, 11), (5, 12),
-- SPV Sumatera (Medan & Batam)
(6, 14), (6, 15),
-- Kasir site lainnya
(7, 5),
(8, 4),
(9, 13),
(10, 15),
-- User Role Partner
(11, 1), (11, 2), (11, 3), (11, 5),
(12, 1), (12, 2), (12, 4), (12, 5),
(13, 1), (13, 2), (13, 5), (13, 14)
ON CONFLICT (user_id, site_id) DO NOTHING;

-- ============================================================================
-- 5b. Master Season (sea), Group (gro) & Category (ctg)
-- ============================================================================
INSERT INTO sea (sea_id, sea_code, sea_name, sea_year, seagroup, is_active) VALUES
(241, 'SS24', 'Spring Summer 2024', 2024, 'SS', FALSE),
(242, 'FW24', 'Fall Winter 2024',   2024, 'FW', FALSE),
(251, 'SS25', 'Spring Summer 2025', 2025, 'SS', TRUE),
(252, 'FW25', 'Fall Winter 2025',   2025, 'FW', TRUE),
(261, 'SS26', 'Spring Summer 2026', 2026, 'SS', TRUE),
(262, 'FW26', 'Fall Winter 2026',   2026, 'FW', TRUE)
ON CONFLICT (sea_id) DO UPDATE
SET sea_code  = EXCLUDED.sea_code,
    sea_name  = EXCLUDED.sea_name,
    sea_year  = EXCLUDED.sea_year,
    seagroup  = EXCLUDED.seagroup,
    is_active = EXCLUDED.is_active;

INSERT INTO gro (gro_id, gro_name, gro_descr) VALUES
(10, 'FOOTWEAR',  'Sepatu dan sandal pria maupun wanita'),
(15, 'APPAREL',   'Pakaian fashion dewasa dan kasual'),
(20, 'BAGS',      'Tas kerja, ransel, tote bag, dan tas bahu'),
(30, 'LUGGAGE',   'Koper dan perlengkapan perjalanan'),
(35, 'WATCHES',   'Jam tangan dan aksesoris gaya hidup'),
(40, 'BEAUTY',    'Kosmetik, perawatan kulit (skincare), dan parfum'),
(50, 'KIDS',      'Mainan edukasi, perlengkapan bayi, dan pakaian anak'),
(60, 'HOME',      'Perlengkapan rumah tangga, bedding, dan dapur')
ON CONFLICT (gro_id) DO UPDATE
SET gro_name  = EXCLUDED.gro_name,
    gro_descr = EXCLUDED.gro_descr;

INSERT INTO ctg (ctg_id, ctg_code, ctg_name, ctg_descr, gro_id, is_active) VALUES
(101, 'SEPATU',     'Sepatu',            'Sepatu kasual, formal, dan sneakers',          10, TRUE),
(102, 'SANDAL',     'Sandal',            'Sandal santai dan fashion',                    10, TRUE),
(103, 'FOOT_ACC',   'Aksesoris Sepatu',  'Insole, tali sepatu, dan perawatan sepatu',    10, TRUE),
(151, 'ATASAN',     'Atasan & Polo',     'Kaos polo, kemeja, dan jaket',                 15, TRUE),
(152, 'BAWAHAN',    'Celana & Denim',    'Celana panjang, chino, dan jeans',             15, TRUE),
(201, 'TAS',        'Tas & Ransel',      'Tas tangan, ransel, dan tas kerja',            20, TRUE),
(202, 'DOMPET',     'Dompet & Pouch',    'Dompet kulit dan organizer kecil',             20, TRUE),
(203, 'TAS_TRVL',   'Tas Travel',        'Duffel bag dan cabin organizer',               20, TRUE),
(301, 'KOPER',      'Koper Spinner',     'Koper kabin dan bagasi ukuran besar',          30, TRUE),
(302, 'OUT_SANDAL', 'Sandal Outlet',     'Koleksi sandal clearance outlet',              30, TRUE),
(303, 'OUT_TAS',    'Tas Outlet',        'Koleksi tas clearance outlet',                 30, TRUE),
(351, 'JAM',        'Jam Tangan',        'Jam tangan analog, chronograph, dan digital',  35, TRUE),
(401, 'SKINCARE',   'Perawatan Kulit',   'Serum, krim malam, pembersih, dan essence',    40, TRUE),
(402, 'PARFUM',     'Parfum & Mist',     'Eau de Parfum, Eau de Toilette, dan body mist',40, TRUE),
(403, 'KOSMETIK',   'Makeup & Kosmetik', 'Lip velvet, foundation, dan riasan wajah',     40, TRUE),
(501, 'MAINAN',     'Mainan Anak',       'Building set, diecast, dan mainan edukasi',    50, TRUE),
(502, 'BAYI',       'Perlengkapan Bayi', 'Pakaian bayi baru lahir dan botol susu',       50, TRUE),
(503, 'PKN_ANAK',   'Pakaian Anak',      'Kaos, celana, dan jaket anak',                 50, TRUE),
(601, 'BEDDING',    'Kamar Tidur',       'Bantal, sprei, dan perlengkapan tidur',        60, TRUE),
(602, 'DAPUR',      'Peralatan Dapur',   'Pisau dapur, panci, dan mesin kopi',           60, TRUE),
(603, 'DEKORASI',   'Dekorasi Rumah',    'Kotak penyimpanan dan aksesori interior',      60, TRUE)
ON CONFLICT (ctg_id) DO UPDATE
SET ctg_code  = EXCLUDED.ctg_code,
    ctg_name  = EXCLUDED.ctg_name,
    ctg_descr = EXCLUDED.ctg_descr,
    gro_id    = EXCLUDED.gro_id,
    is_active = EXCLUDED.is_active;

-- ============================================================================
-- 6. Master SKU (28 SKU Lintas Unit & Brand) & Multi-Barcode (32 Barcode)
-- ============================================================================
INSERT INTO sku (
    sku_id, sku_isdisabled, sku_code, sku_name, product_code, variance_code, skuopt_code,
    brand_id, is_consignment, partner_id, origro, orictg, gro_id, ctg_id, sea_id,
    sellprice, disctype, discvalue, is_taxable, sync_version
) VALUES
-- Unit 1 (Fashion & Footwear)
(1001, FALSE, 'GEOX-SP-001', 'GEOX Nebula Man Black 42', 'NEBULA', 'BLACK', '42', 101, FALSE, NULL, 'FOOTWEAR', 'SEPATU', 10, 101, 262, 2499000.00, 'NONE', 0.00, TRUE, 1),
(1002, FALSE, 'GEOX-SP-002', 'GEOX Spherica Woman White 38', 'SPHERICA', 'WHITE', '38', 101, FALSE, NULL, 'FOOTWEAR', 'SEPATU', 10, 101, 251, 2299000.00, 'RATE', 10.00, TRUE, 2),
(1003, FALSE, 'GEOX-SD-001', 'GEOX Strada Man Brown 41', 'STRADA', 'BROWN', '41', 101, FALSE, NULL, 'FOOTWEAR', 'SANDAL', 10, 102, 251, 1399000.00, 'NONE', 0.00, TRUE, 3),
(1004, FALSE, 'GEOX-SD-002', 'GEOX Brionia Woman Beige 37', 'BRIONIA', 'BEIGE', '37', 101, FALSE, NULL, 'FOOTWEAR', 'SANDAL', 10, 102, 252, 1499000.00, 'VALUE', 100000.00, TRUE, 4),
(1005, FALSE, 'GEOX-TS-001', 'GEOX Urban Backpack Black', 'URBAN-BP', 'BLACK', 'OS', 101, FALSE, NULL, 'BAGS', 'TAS', 20, 201, 261, 1899000.00, 'NONE', 0.00, TRUE, 5),
(1006, FALSE, 'GEOX-TS-002', 'GEOX Classic Tote Bag Navy', 'CLASSIC-TB', 'NAVY', 'OS', 101, FALSE, NULL, 'BAGS', 'TAS', 20, 201, 261, 1699000.00, 'RATE', 15.00, TRUE, 6),
(1007, FALSE, 'CLK-SP-001', 'Clarks Wallabee Maple Suede 42', 'WALLABEE', 'MAPLE', '42', 102, TRUE, 1, 'FOOTWEAR', 'SEPATU', 10, 101, 262, 2899000.00, 'NONE', 0.00, TRUE, 7),
(1008, FALSE, 'CLK-SD-001', 'Clarks Nature Sandal Dark Tan 41', 'NATURE-SD', 'DARK-TAN', '41', 102, TRUE, 1, 'FOOTWEAR', 'SANDAL', 10, 102, 251, 1599000.00, 'RATE', 5.00, TRUE, 8),
(1009, FALSE, 'ECCO-SP-001', 'ECCO Soft 7 Men Leather White 42', 'SOFT7', 'WHITE', '42', 103, FALSE, NULL, 'FOOTWEAR', 'SEPATU', 10, 101, 261, 3199000.00, 'NONE', 0.00, TRUE, 11),
(1010, FALSE, 'HP-SP-001', 'Hush Puppies Bounce Loafer Tan 41', 'BOUNCE', 'TAN', '41', 104, FALSE, NULL, 'FOOTWEAR', 'SEPATU', 10, 101, 252, 1799000.00, 'RATE', 10.00, TRUE, 12),
(1011, FALSE, 'PDR-TS-001', 'Pedro Structured Leather Briefcase Black', 'STRUCT-BC', 'BLACK', 'OS', 105, FALSE, NULL, 'BAGS', 'TAS', 20, 201, 262, 1999000.00, 'NONE', 0.00, TRUE, 13),
(1012, FALSE, 'LAC-AP-001', 'Lacoste Classic Pique Polo Navy L', 'L1212', 'NAVY', 'L', 110, FALSE, NULL, 'APPAREL', 'PAKAIAN', 15, 151, 261, 1699000.00, 'NONE', 0.00, TRUE, 14),
(1013, FALSE, 'LEV-AP-001', 'Levi''s 501 Original Fit Indigo 32', '501-ORIG', 'INDIGO', '32', 113, FALSE, NULL, 'APPAREL', 'PAKAIAN', 15, 152, 252, 1499000.00, 'NONE', 0.00, TRUE, 15),
(1014, FALSE, 'COH-TS-001', 'Coach Tabby Shoulder Bag 26 Chalk', 'TABBY-26', 'CHALK', 'OS', 117, TRUE, 1, 'BAGS', 'TAS', 20, 201, 262, 8999000.00, 'NONE', 0.00, TRUE, 16),

-- Unit 2 (Lifestyle & Travel)
(2001, FALSE, 'SAM-LG-001', 'Samsonite Cosmolite Spinner 55cm Black', 'COSMOLITE', 'BLACK', '55CM', 201, FALSE, NULL, 'LUGGAGE', 'KOPER', 30, 301, 262, 7499000.00, 'NONE', 0.00, TRUE, 9),
(2002, FALSE, 'SAM-BP-001', 'Samsonite Biz2Go Daypack Grey', 'BIZ2GO', 'GREY', 'OS', 201, FALSE, NULL, 'BAGS', 'TAS', 20, 201, 261, 2599000.00, 'VALUE', 150000.00, TRUE, 10),
(2003, FALSE, 'AMT-LG-001', 'American Tourister Curio Spinner 68cm Yellow', 'CURIO', 'YELLOW', '68CM', 202, FALSE, NULL, 'LUGGAGE', 'KOPER', 30, 301, 251, 2999000.00, 'RATE', 15.00, TRUE, 17),
(2004, FALSE, 'TUM-BP-001', 'TUMI Alpha Bravo Navigation Backpack', 'ALPHA-NAV', 'OBSIDIAN', 'OS', 204, TRUE, 3, 'BAGS', 'TAS', 20, 201, 262, 11499000.00, 'NONE', 0.00, TRUE, 18),
(2005, FALSE, 'SKO-WT-001', 'Seiko Prospex Speedtimer Chronograph', 'PROSPEX', 'PANDA', 'OS', 209, TRUE, 3, 'WATCHES', 'JAM_TANGAN', 35, 351, 262, 9850000.00, 'NONE', 0.00, TRUE, 19),

-- Unit 4 (Beauty & Fragrance)
(4001, FALSE, 'LNC-SK-001', 'Lancome Advanced Genifique Serum 50ml', 'GENIFIQUE', 'CLEAR', '50ML', 401, FALSE, NULL, 'BEAUTY', 'SKINCARE', 40, 401, 262, 2150000.00, 'NONE', 0.00, TRUE, 20),
(4002, FALSE, 'EST-SK-001', 'Estee Lauder Advanced Night Repair 50ml', 'ANR-50', 'AMBER', '50ML', 402, FALSE, NULL, 'BEAUTY', 'SKINCARE', 40, 401, 262, 2250000.00, 'NONE', 0.00, TRUE, 21),
(4003, FALSE, 'SKI-SK-001', 'SK-II Facial Treatment Essence 230ml', 'FTE-230', 'CLEAR', '230ML', 405, TRUE, 2, 'BEAUTY', 'SKINCARE', 40, 401, 261, 3450000.00, 'NONE', 0.00, TRUE, 22),
(4004, FALSE, 'DIO-FR-001', 'Dior Sauvage Eau de Parfum 100ml', 'SAUVAGE', 'EDP', '100ML', 408, TRUE, 2, 'BEAUTY', 'PARFUM', 40, 402, 262, 2850000.00, 'NONE', 0.00, TRUE, 23),

-- Unit 5 (Kids & Toys)
(5001, FALSE, 'LGO-TY-001', 'LEGO Technic Porsche 911 RSR', 'TECH-911', 'WHITE', 'SET', 501, FALSE, NULL, 'TOYS', 'MAINAN', 50, 501, 262, 2799000.00, 'NONE', 0.00, TRUE, 24),
(5002, FALSE, 'MTC-KD-001', 'Mothercare Newborn Starter Set 8pcs', 'NB-START', 'CREAM', '0-3M', 502, TRUE, 4, 'KIDS', 'BAYI', 50, 502, 261, 899000.00, 'RATE', 10.00, TRUE, 25),

-- Unit 6 (Home & Living)
(6001, FALSE, 'KKL-HM-001', 'King Koil NanoFiber Pillow King Size', 'NANO-PLW', 'WHITE', 'KING', 601, TRUE, 5, 'HOME', 'BEDDING', 60, 601, 262, 950000.00, 'NONE', 0.00, TRUE, 26),
(6002, FALSE, 'ZWL-HM-001', 'Zwilling Four Star Knife Block Set 7pcs', 'FOURSTAR-7', 'SILVER', 'SET', 604, FALSE, NULL, 'HOME', 'DAPUR', 60, 602, 262, 5499000.00, 'VALUE', 500000.00, TRUE, 27),
(6003, FALSE, 'NSP-HM-001', 'Nespresso Essenza Mini Coffee Machine Black', 'ESSENZA', 'BLACK', 'UNIT', 608, TRUE, 5, 'HOME', 'DAPUR', 60, 602, 262, 2799000.00, 'NONE', 0.00, TRUE, 28)
ON CONFLICT (sku_id) DO UPDATE
SET gro_id         = EXCLUDED.gro_id,
    ctg_id         = EXCLUDED.ctg_id,
    sea_id         = EXCLUDED.sea_id,
    is_consignment = EXCLUDED.is_consignment,
    partner_id     = EXCLUDED.partner_id;

INSERT INTO sku_barcode (barcode_id, sku_id, brand_id, barcode, is_primary, sync_version, is_active) VALUES
(1,  1001, 101, '8050036100011', TRUE,  1,  TRUE),
(2,  1001, 101, 'GEOX-SP-001-42', FALSE, 2,  TRUE),
(3,  1002, 101, '8050036100028', TRUE,  3,  TRUE),
(4,  1003, 101, '8050036100035', TRUE,  4,  TRUE),
(5,  1004, 101, '8050036100042', TRUE,  5,  TRUE),
(6,  1005, 101, '8050036100059', TRUE,  6,  TRUE),
(7,  1005, 101, 'GEOX-TS-001-OS', FALSE, 7,  TRUE),
(8,  1006, 101, '8050036100066', TRUE,  8,  TRUE),
(9,  1007, 102, '5059304000011', TRUE,  9,  TRUE),
(10, 1008, 102, '5059304000028', TRUE,  10, TRUE),
(11, 2001, 201, '5400520100016', TRUE,  11, TRUE),
(12, 2002, 201, '5400520100023', TRUE,  12, TRUE),
(13, 1009, 103, '7374351000019', TRUE,  13, TRUE),
(14, 1010, 104, '8845421000012', TRUE,  14, TRUE),
(15, 1011, 105, '8886421000015', TRUE,  15, TRUE),
(16, 1012, 110, '3608071000018', TRUE,  16, TRUE),
(17, 1013, 113, '5400987000014', TRUE,  17, TRUE),
(18, 1014, 117, '1950311000017', TRUE,  18, TRUE),
(19, 2003, 202, '5400520200013', TRUE,  19, TRUE),
(20, 2004, 204, '7423151000016', TRUE,  20, TRUE),
(21, 2005, 209, '4954628000019', TRUE,  21, TRUE),
(22, 4001, 401, '3614272000018', TRUE,  22, TRUE),
(23, 4002, 402, '8871674000015', TRUE,  23, TRUE),
(24, 4003, 405, '4979006000016', TRUE,  24, TRUE),
(25, 4004, 408, '3348901000017', TRUE,  25, TRUE),
(26, 5001, 501, '5702016000016', TRUE,  26, TRUE),
(27, 5002, 502, '5023519000013', TRUE,  27, TRUE),
(28, 6001, 601, '8997012000015', TRUE,  28, TRUE),
(29, 6002, 604, '4009839000010', TRUE,  29, TRUE),
(30, 6003, 608, '7630047000014', TRUE,  30, TRUE),
(31, 4004, 408, 'DIOR-SAUV-100', FALSE, 31, TRUE),
(32, 5001, 501, 'LEGO-42096',    FALSE, 32, TRUE)
ON CONFLICT (barcode_id) DO NOTHING;

-- ============================================================================
-- 6b. Bulk Sample SKU & Barcode (30–40 SKU per Brand untuk seluruh 60 Brand)
--     Menggunakan sku_id = brand_id * 100 + seq (10101..60840) agar bebas bentrok
-- ============================================================================
INSERT INTO sku (
    sku_id, sku_isdisabled, sku_code, sku_name, product_code, variance_code, skuopt_code,
    brand_id, is_consignment, partner_id, origro, orictg, gro_id, ctg_id, sea_id,
    sellprice, disctype, discvalue, is_taxable, sync_version
)
SELECT
    (b.brand_id * 100) + gs AS sku_id,
    (gs % 25 = 0) AS sku_isdisabled,
    b.brand_code || '-PRD-' || LPAD(gs::text, 3, '0') AS sku_code,
    b.brand_name || ' ' ||
        CASE b.unit_id
            WHEN 1 THEN (ARRAY['Sneakers', 'Loafer', 'Sandal', 'Tote Bag', 'Polo Shirt', 'Jacket'])[(gs % 6) + 1]
            WHEN 2 THEN (ARRAY['Spinner Luggage', 'Cabin Bag', 'Travel Backpack', 'Chrono Watch', 'Sunglasses', 'Organizer'])[(gs % 6) + 1]
            WHEN 3 THEN (ARRAY['Clearance Tee', 'Basic Chino', 'Outlet Sandal', 'Canvas Tote', 'Seasonal Cap', 'Polo Basic'])[(gs % 6) + 1]
            WHEN 4 THEN (ARRAY['Hydra Serum', 'Night Cream', 'Eau de Parfum', 'Facial Cleanser', 'Lip Velvet', 'Sunscreen'])[(gs % 6) + 1]
            WHEN 5 THEN (ARRAY['Building Set', 'Kids Tee', 'Baby Romper', 'Diecast Car', 'School Backpack', 'Plush Toy'])[(gs % 6) + 1]
            ELSE        (ARRAY['Memory Pillow', 'Fitted Sheet', 'Chef Knife Set', 'Nonstick Pan', 'Storage Box', 'Coffee Capsule'])[(gs % 6) + 1]
        END || ' ' ||
        (ARRAY['Black', 'White', 'Navy', 'Beige', 'Brown', 'Grey', 'Silver'])[(gs % 7) + 1] || ' #' || gs AS sku_name,
    b.brand_code || '-P' || LPAD(((gs - 1) / 3 + 1)::text, 2, '0') AS product_code,
    (ARRAY['BLACK', 'WHITE', 'NAVY', 'BEIGE', 'BROWN', 'GREY', 'SILVER'])[(gs % 7) + 1] AS variance_code,
    (ARRAY['S', 'M', 'L', 'XL', 'OS', '40', '41', '42'])[(gs % 8) + 1] AS skuopt_code,
    b.brand_id,
    b.is_consignment,
    b.partner_id,
    CASE b.unit_id
        WHEN 1 THEN 'FASHION'
        WHEN 2 THEN 'LIFESTYLE'
        WHEN 3 THEN 'OUTLET'
        WHEN 4 THEN 'BEAUTY'
        WHEN 5 THEN 'KIDS'
        ELSE 'HOME'
    END AS origro,
    CASE b.unit_id
        WHEN 1 THEN (ARRAY['SEPATU', 'SANDAL', 'TAS', 'PAKAIAN'])[(gs % 4) + 1]
        WHEN 2 THEN (ARRAY['KOPER', 'TAS', 'JAM_TANGAN', 'AKSESORIS'])[(gs % 4) + 1]
        WHEN 3 THEN (ARRAY['PAKAIAN', 'SANDAL', 'TAS'])[(gs % 3) + 1]
        WHEN 4 THEN (ARRAY['SKINCARE', 'PARFUM', 'KOSMETIK'])[(gs % 3) + 1]
        WHEN 5 THEN (ARRAY['MAINAN', 'BAYI', 'PAKAIAN_ANAK'])[(gs % 3) + 1]
        ELSE        (ARRAY['BEDDING', 'DAPUR', 'DEKORASI'])[(gs % 3) + 1]
    END AS orictg,
    b.unit_id * 10 AS gro_id,
    b.unit_id * 100 + (gs % 3) + 1 AS ctg_id,
    (ARRAY[251, 252, 261, 262])[(gs % 4) + 1] AS sea_id,
    (499000 + ((b.brand_id % 10) * 150000) + (gs * 50000))::DECIMAL(15, 2) AS sellprice,
    CASE
        WHEN gs % 7 = 0 THEN 'RATE'
        WHEN gs % 11 = 0 THEN 'VALUE'
        ELSE 'NONE'
    END AS disctype,
    CASE
        WHEN gs % 7 = 0 THEN 10.00
        WHEN gs % 11 = 0 THEN 50000.00
        ELSE 0.00
    END AS discvalue,
    TRUE AS is_taxable,
    100 + ((b.brand_id * 100) + gs) AS sync_version
FROM brand b
CROSS JOIN LATERAL generate_series(1, 30 + (b.brand_id % 11)) AS gs
ON CONFLICT (sku_id) DO UPDATE
SET is_consignment = EXCLUDED.is_consignment,
    partner_id     = EXCLUDED.partner_id;

INSERT INTO sku_barcode (barcode_id, sku_id, brand_id, barcode, is_primary, sync_version, is_active)
SELECT
    s.sku_id AS barcode_id,
    s.sku_id,
    s.brand_id,
    '899' || LPAD(s.brand_id::text, 3, '0') || LPAD((s.sku_id % 100)::text, 7, '0') AS barcode,
    TRUE AS is_primary,
    s.sync_version,
    NOT s.sku_isdisabled AS is_active
FROM sku s
WHERE s.sku_id >= 10100
ON CONFLICT (barcode_id) DO NOTHING;

-- ============================================================================
-- 7. Harga Khusus Site (sku_branch_price)
-- ============================================================================
INSERT INTO sku_branch_price (
    site_id, sku_id, sellprice, disctype, discvalue, effective_from, effective_to, sync_version
) VALUES
(1,  1001, 2299000.00, 'NONE',  0.00,      '2026-01-01 00:00:00', '2026-12-31 23:59:59', 10),
(3,  1005, 1799000.00, 'VALUE', 50000.00,  '2026-01-01 00:00:00', '2026-12-31 23:59:59', 11),
(5,  1014, 8799000.00, 'NONE',  0.00,      '2026-10-01 00:00:00', '2026-12-31 23:59:59', 12),
(4,  4003, 3299000.00, 'NONE',  0.00,      '2026-11-01 00:00:00', '2026-12-31 23:59:59', 13),
(13, 2003, 2899000.00, 'RATE',  10.00,     '2026-11-01 00:00:00', '2026-12-31 23:59:59', 14),
(14, 6002, 5299000.00, 'VALUE', 300000.00, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 15)
ON CONFLICT (site_id, sku_id, effective_from) DO NOTHING;

-- ============================================================================
-- 8. Customers, Salespersons (16 SPG di 15 Site) & Site Events
-- ============================================================================
INSERT INTO customer (customer_id, customer_code, customer_name, gender, phone, email, is_active) VALUES
(1, 'WALKIN',   'Walk-in Customer',   NULL, NULL,           NULL,                        TRUE),
(2, 'CUST-001', 'Budi Santoso',       'M',  '081234567890', 'budi.santoso@example.com',  TRUE),
(3, 'CUST-002', 'Siti Rahmawati',     'F',  '081298765432', 'siti.rahma@example.com',    TRUE),
(4, 'CUST-003', 'Hendro Gunawan',     'M',  '081187654321', 'hendro.g@example.com',      TRUE),
(5, 'CUST-004', 'Clarissa Halim',     'F',  '081322334455', 'clarissa.h@example.com',    TRUE),
(6, 'CUST-005', 'Dr. Andi Pratama',   'M',  '081144556677', 'andi.pratama@example.com',  TRUE)
ON CONFLICT (customer_id) DO UPDATE
SET customer_code = EXCLUDED.customer_code,
    customer_name = EXCLUDED.customer_name,
    gender        = EXCLUDED.gender,
    phone         = EXCLUDED.phone,
    email         = EXCLUDED.email,
    is_active     = EXCLUDED.is_active;

INSERT INTO salesperson (salesperson_id, salesperson_code, salesperson_name, site_id, partner_id, is_active) VALUES
(1,  'SPG-01', 'Andi Wijaya',        1,  NULL, TRUE),
(2,  'SPG-02', 'Dewi Lestari',       2,  1,    TRUE),
(3,  'SPG-03', 'Rina Kartika',       3,  NULL, TRUE),
(4,  'SPG-04', 'Fajar Nugroho',      4,  2,    TRUE),
(5,  'SPG-05', 'Nadia Kusuma',       1,  NULL, TRUE),
(6,  'SPG-06', 'Reza Mahendra',      5,  1,    TRUE),
(7,  'SPG-07', 'Maya Sari',          6,  4,    TRUE),
(8,  'SPG-08', 'Dian Permata',       7,  NULL, TRUE),
(9,  'SPG-09', 'Rizky Ramadhan',     8,  NULL, TRUE),
(10, 'SPG-10', 'Putri Maharani',     9,  NULL, TRUE),
(11, 'SPG-11', 'Agus Setiawan',      10, 5,    TRUE),
(12, 'SPG-12', 'Larasati Utami',     11, 2,    TRUE),
(13, 'SPG-13', 'Bayu Saputra',       12, NULL, TRUE),
(14, 'SPG-14', 'Nurul Hidayah',      13, 3,    TRUE),
(15, 'SPG-15', 'Daniel Sitompul',    14, 3,    TRUE),
(16, 'SPG-16', 'Hendra Saputra',     15, NULL, FALSE)
ON CONFLICT (salesperson_id) DO UPDATE
SET partner_id = EXCLUDED.partner_id;

INSERT INTO siteevent (siteevent_id, site_id, event_code, event_name, start_at, end_at, is_active) VALUES
(1, 1,  'EVT-JKT01-YE26', 'Year-End Sale Pondok Indah',     '2026-12-01 00:00:00', '2026-12-31 23:59:59', TRUE),
(2, 3,  'EVT-BDG01-BW26', 'GEOX Brand Week Bandung',        '2026-12-10 00:00:00', '2026-12-25 23:59:59', TRUE),
(3, 5,  'EVT-JKT03-LUX26','Luxury Beauty Gala Senayan',     '2026-12-05 00:00:00', '2026-12-31 23:59:59', TRUE),
(4, 13, 'EVT-MKS01-HOL26','Makassar Holiday Travel Fair',   '2026-12-12 00:00:00', '2026-12-31 23:59:59', TRUE)
ON CONFLICT (siteevent_id) DO NOTHING;

-- ============================================================================
-- 9. Promo Items (15 Promo Item Lintas Unit, Partner, Mix & Match & Jadwal) + Rules (promoitem_target, promoitem_site, promoitem_tier)
-- ============================================================================
INSERT INTO promoitem (
    promoitem_id, promoitem_code, promoitem_name, promoitem_type, unit_id, partner_id,
    start_at, end_at, priority, is_combinable, min_tx_amount,
    item_match_mode, trigger_qty, reward_qty,
    discount_type, discount_value, bundle_price, max_discount_amount, valid_days, sync_version, is_active
) VALUES
(1,  'DISC10-FOOTWEAR',   'Diskon 10% Sepatu GEOX Pilihan',                  'ITEM_DISC',   1, NULL, '2026-01-01 00:00:00', '2026-12-31 23:59:59', 10, TRUE,  0.00,       'MIX_MATCH',    1.000, 0.000, 'RATE',         10.00,     NULL,       500000.00, NULL,            1,  TRUE),
(2,  'YE-CASHBACK-100K',  'Potongan Belanja Fashion Rp 100.000',             'TX_DISC',     1, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 20, FALSE, 2000000.00, 'MIX_MATCH',    1.000, 0.000, 'VALUE',        100000.00, NULL,       NULL,      NULL,            2,  TRUE),
(3,  'BUY2-SANDAL',       'Beli 2 Sandal GEOX Gratis 1',                     'BUY_X_GET_Y', 1, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 30, FALSE, 0.00,       'MIX_MATCH',    2.000, 1.000, 'FREE_ITEM',    1.00,      NULL,       NULL,      '1,2,3,4,5,6,7', 3,  TRUE),
(4,  'BUNDLE-TAS-SEPATU', 'Paket Bundling Sepatu + Tas GEOX',                'BUNDLE',      1, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 40, FALSE, 0.00,       'ALL_REQUIRED', 2.000, 0.000, 'BUNDLE_PRICE', 0.00,      3899000.00, NULL,      NULL,            4,  FALSE),
(5,  'ALL-FSH-5PCT',      'Diskon 5% Semua Barang Unit Fashion',             'ITEM_DISC',   1, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 50, TRUE,  0.00,       'MIX_MATCH',    1.000, 0.000, 'RATE',         5.00,      NULL,       250000.00, NULL,            5,  TRUE),
(6,  'SAM-TRAVEL-150K',   'Potongan Rp 150.000 Produk Samsonite',            'ITEM_DISC',   2, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 15, FALSE, 1500000.00, 'MIX_MATCH',    1.000, 0.000, 'VALUE',        150000.00, NULL,       NULL,      NULL,            6,  TRUE),
(7,  'BTY-GLOW-10PCT',    'Diskon 10% Semua Produk Beauty',                  'ITEM_DISC',   4, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 25, TRUE,  1000000.00, 'MIX_MATCH',    1.000, 0.000, 'RATE',         10.00,     NULL,       400000.00, '5,6,7',         7,  TRUE),
(8,  'LEGO-HOLIDAY-200K', 'Potongan Rp 200.000 Koleksi LEGO',                'ITEM_DISC',   5, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 18, FALSE, 1500000.00, 'MIX_MATCH',    1.000, 0.000, 'VALUE',        200000.00, NULL,       NULL,      NULL,            8,  TRUE),
(9,  'HOME-YEAREND-250K', 'Cashback Rp 250.000 Home & Living',               'TX_DISC',     6, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 22, FALSE, 3000000.00, 'MIX_MATCH',    1.000, 0.000, 'VALUE',        250000.00, NULL,       NULL,      NULL,            9,  TRUE),
(10, 'LANCOME-VIP-15PCT', 'Diskon Spesial 15% Lancome Paris',                'ITEM_DISC',   4, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 12, FALSE, 0.00,       'MIX_MATCH',    1.000, 0.000, 'RATE',         15.00,     NULL,       500000.00, NULL,            10, TRUE),
(11, 'MITRAMODE-10PCT',   'Diskon 10% Koleksi Konsinyasi Mitra Mode',        'ITEM_DISC',   1, 1,    '2026-01-01 00:00:00', '2026-12-31 23:59:59', 14, TRUE,  0.00,       'MIX_MATCH',    1.000, 0.000, 'RATE',         10.00,     NULL,       350000.00, NULL,            11, TRUE),
(12, 'PRESTIGE-BTY-150K', 'Potongan Rp 150.000 Kosmetik Prestige Konsinyasi','ITEM_DISC',   4, 2,    '2026-12-01 00:00:00', '2026-12-31 23:59:59', 16, FALSE, 1500000.00, 'MIX_MATCH',    1.000, 0.000, 'VALUE',        150000.00, NULL,       NULL,      NULL,            12, TRUE),
(13, 'NOV-FOOTWEAR-FEST', 'Festival Sepatu November (Berakhir)',             'ITEM_DISC',   1, NULL, (CURRENT_DATE - INTERVAL '40 days')::timestamp, (CURRENT_DATE - INTERVAL '10 days') + TIME '23:59:59', 30, FALSE, 0.00, 'MIX_MATCH', 1.000, 0.000, 'RATE', 15.00, NULL, 300000.00, NULL, 13, TRUE),
(14, 'NEXTMONTH-BUNDLE',  'Paket Bundling Koleksi Baru (Terjadwal)',         'BUNDLE',      1, 1,    (CURRENT_DATE + INTERVAL '10 days')::timestamp, (CURRENT_DATE + INTERVAL '40 days') + TIME '23:59:59', 25, FALSE, 0.00, 'ALL_REQUIRED', 2.000, 0.000, 'BUNDLE_PRICE', 0.00, 4250000.00, NULL, NULL, 14, TRUE),
(15, 'MIX3-FOOTWEAR-SET', 'Mix & Match Beli 3 Koleksi Pilihan Rp 4.499.000', 'BUNDLE',      1, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 19, FALSE, 0.00,       'MIX_MATCH',    3.000, 0.000, 'BUNDLE_PRICE', 0.00,      4499000.00, NULL,      NULL,            15, TRUE),
(16, 'SS25-CLEARANCE-20', 'Diskon 20% Koleksi Season SS25',                  'ITEM_DISC',   1, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 28, TRUE,  0.00,       'MIX_MATCH',    1.000, 0.000, 'RATE',         20.00,     NULL,       500000.00, NULL,            16, TRUE),
(17, 'FOOTWEAR-GRO-10',   'Diskon 10% Grup Footwear (Kecuali New Arrival)',  'ITEM_DISC',   1, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 35, FALSE, 0.00,       'MIX_MATCH',    1.000, 0.000, 'RATE',         10.00,     NULL,       350000.00, NULL,            17, TRUE)
ON CONFLICT (promoitem_id) DO UPDATE
SET partner_id      = EXCLUDED.partner_id,
    item_match_mode = EXCLUDED.item_match_mode,
    trigger_qty     = EXCLUDED.trigger_qty,
    reward_qty      = EXCLUDED.reward_qty,
    discount_type   = EXCLUDED.discount_type,
    discount_value  = EXCLUDED.discount_value,
    bundle_price    = EXCLUDED.bundle_price;

INSERT INTO promoitem_target (promoitem_target_id, promoitem_id, target_type, target_code, min_qty, item_role) VALUES
(1,  1,  'CATEGORY', 'SEPATU',      1.000, 'TRIGGER'),
(2,  3,  'CATEGORY', 'SANDAL',      2.000, 'TRIGGER'),
(3,  3,  'SKU',      'GEOX-SD-001', 1.000, 'REWARD'),
(4,  4,  'SKU',      'GEOX-SP-001', 1.000, 'TRIGGER'),
(5,  4,  'SKU',      'GEOX-TS-001', 1.000, 'TRIGGER'),
(7,  6,  'BRAND',    'SAMSONITE',   1.000, 'TRIGGER'),
(9,  8,  'BRAND',    'LEGO',        1.000, 'TRIGGER'),
(11, 10, 'BRAND',    'LANCOME',     1.000, 'TRIGGER'),
(12, 11, 'SKU',      'CLK-SP-001',  1.000, 'TRIGGER'),
(13, 11, 'SKU',      'COH-TS-001',  1.000, 'TRIGGER'),
(14, 12, 'SKU',      'SKI-SK-001',  1.000, 'TRIGGER'),
(15, 12, 'SKU',      'DIO-FR-001',  1.000, 'TRIGGER'),
(16, 15, 'SKU',      'GEOX-SP-001', 1.000, 'TRIGGER'),
(17, 15, 'SKU',      'GEOX-SD-001', 1.000, 'TRIGGER'),
(18, 15, 'SKU',      'GEOX-TS-001', 1.000, 'TRIGGER'),
(19, 15, 'SKU',      'ECCO-SP-001', 1.000, 'TRIGGER'),
(20, 15, 'SKU',      'HP-SP-001',   1.000, 'TRIGGER'),
(21, 15, 'SKU',      'PDR-TS-001',  1.000, 'TRIGGER'),
(26, 16, 'SEASON',   '251',         1.000, 'TRIGGER'),
(27, 17, 'GROUP',    '10',          1.000, 'TRIGGER'),
(28, 17, 'SKU',      'GEOX-SP-001', 1.000, 'EXCLUDE')
ON CONFLICT (promoitem_target_id) DO NOTHING;

INSERT INTO promoitem_site (promoitem_id, site_id) VALUES
(1, 1), (1, 2), (1, 5),
(3, 1), (3, 3),
(6, 1), (6, 4), (6, 5), (6, 13), (6, 14),
(7, 1), (7, 2), (7, 4), (7, 5), (7, 11), (7, 13), (7, 14),
(8, 1), (8, 3), (8, 6), (8, 8), (8, 9), (8, 12),
(10, 1), (10, 5), (10, 14)
ON CONFLICT (promoitem_id, site_id) DO NOTHING;

INSERT INTO promoitem_tier (promoitem_tier_id, promoitem_id, min_qty, customer_tier, discount_type, discount_value) VALUES
(1, 1,  1.000, 'ALL', 'RATE', 10.00),
(2, 1,  2.000, 'VIP', 'RATE', 15.00),
(3, 10, 2.000, 'VIP', 'RATE', 20.00)
ON CONFLICT (promoitem_tier_id) DO NOTHING;

-- ============================================================================
-- 10. Shifts, Sales Transactions (Immutable), Payments & Audit Logs
-- ============================================================================
INSERT INTO shift (shift_id, site_id, terminal_id, cashier_id, opened_at, closed_at, opening_cash, closing_cash, shift_status) VALUES
(1, 1,  1,  3, CURRENT_DATE - INTERVAL '1 day' + TIME '09:00:00', CURRENT_DATE - INTERVAL '1 day' + TIME '17:00:00', 500000.00, 2799000.00, 'CLOSED'),
(2, 1,  1,  3, CURRENT_DATE + TIME '09:00:00', NULL, 500000.00, NULL, 'OPEN'),
(3, 2,  3,  3, CURRENT_DATE + TIME '09:30:00', NULL, 500000.00, NULL, 'OPEN'),
(4, 5,  8,  7, CURRENT_DATE + TIME '09:15:00', NULL, 1000000.00, NULL, 'OPEN'),
(5, 4,  6,  8, CURRENT_DATE + TIME '09:30:00', NULL, 750000.00, NULL, 'OPEN'),
(6, 13, 18, 9, CURRENT_DATE + TIME '10:00:00', NULL, 500000.00, NULL, 'OPEN')
ON CONFLICT (shift_id) DO NOTHING;

INSERT INTO sales_tx (
    tx_id, tx_number, site_id, channel_id, siteevent_id, terminal_id, shift_id,
    cashier_id, salesperson_id, customer_id, txstatus_id, ref_tx_id, tx_date,
    gross_amount, discount_amount, tax_amount, net_amount, void_reason, approved_by, pos_version
) VALUES
(10001, 'JKT01-T01-20261217-0001', 1,  1, 1,    1,  1, 3, 1,  2, 1, NULL,  CURRENT_DATE - INTERVAL '1 day' + TIME '11:15:00', 2299000.00, 0.00,      0.00, 2299000.00, NULL, NULL, '1.0.0'),
(10002, 'JKT01-T01-20261218-0001', 1,  1, 1,    1,  2, 3, 1,  3, 1, NULL,  CURRENT_DATE + TIME '10:20:00',                    2299000.00, 229900.00, 0.00, 2069100.00, NULL, NULL, '1.0.0'),
(10003, 'JKT02-T03-20261218-0001', 2,  1, NULL, 3,  3, 3, 2,  1, 1, NULL,  CURRENT_DATE + TIME '11:05:00',                    3298000.00, 0.00,      0.00, 3298000.00, NULL, NULL, '1.0.0'),
(10004, 'JKT01-T01-20261218-0002', 1,  1, NULL, 1,  2, 3, 1,  1, 2, NULL,  CURRENT_DATE + TIME '11:30:00',                    1399000.00, 0.00,      0.00, 1399000.00, 'Salah input ukuran sepatu', 2, '1.0.0'),
(10005, 'JKT01-T01-20261218-0003', 1,  1, NULL, 1,  2, 3, 1,  2, 3, 10001, CURRENT_DATE + TIME '12:10:00',                   -2299000.00, 0.00,      0.00,-2299000.00, 'Tukar ukuran 42 ke 43', 2, '1.0.0'),
(10006, 'JKT03-T08-20261218-0001', 5,  1, 3,    8,  4, 7, 6,  5, 1, NULL,  CURRENT_DATE + TIME '13:15:00',                   11149000.00, 322500.00, 0.00,10826500.00, NULL, NULL, '1.0.0'),
(10007, 'SBY01-T06-20261218-0001', 4,  1, NULL, 6,  5, 8, 4,  4, 1, NULL,  CURRENT_DATE + TIME '14:05:00',                    6249000.00, 250000.00, 0.00, 5999000.00, NULL, NULL, '1.0.0'),
(10008, 'MKS01-T18-20261218-0001', 13, 1, 4,    18, 6, 9, 14, 6, 1, NULL,  CURRENT_DATE + TIME '14:40:00',                    7499000.00, 150000.00, 0.00, 7349000.00, NULL, NULL, '1.0.0'),
(10009, 'JKT01-T01-20261218-0004', 1,  1, 1,    1,  2, 3, 2,  2, 1, NULL,  CURRENT_DATE + TIME '15:10:00',                    2899000.00, 289900.00, 0.00, 2609100.00, NULL, NULL, '1.0.0')
ON CONFLICT (tx_id) DO NOTHING;

INSERT INTO sales_tx_item (
    tx_item_id, tx_id, sku_id, sku_code, sku_name, partner_id, qty,
    orisellprice, oridisctype, oridiscvalue, sellprice, disctype, discvalue,
    promo_id, promo_discount, is_taxable, tax_amount, subtotal
) VALUES
(100011, 10001, 1001, 'GEOX-SP-001', 'GEOX Nebula Man Black 42',                NULL,  1.000, 2499000.00, 'NONE', 0.00,  2299000.00, 'NONE', 0.00,  NULL, 0.00,      TRUE, 0.00,  2299000.00),
(100021, 10002, 1002, 'GEOX-SP-002', 'GEOX Spherica Woman White 38',            NULL,  1.000, 2299000.00, 'RATE', 10.00, 2299000.00, 'RATE', 10.00, 1,    229900.00, TRUE, 0.00,  2069100.00),
(100031, 10003, 1003, 'GEOX-SD-001', 'GEOX Strada Man Brown 41',                NULL,  1.000, 1399000.00, 'NONE', 0.00,  1399000.00, 'NONE', 0.00,  NULL, 0.00,      TRUE, 0.00,  1399000.00),
(100032, 10003, 1005, 'GEOX-TS-001', 'GEOX Urban Backpack Black',               NULL,  1.000, 1899000.00, 'NONE', 0.00,  1899000.00, 'NONE', 0.00,  NULL, 0.00,      TRUE, 0.00,  1899000.00),
(100041, 10004, 1003, 'GEOX-SD-001', 'GEOX Strada Man Brown 41',                NULL,  1.000, 1399000.00, 'NONE', 0.00,  1399000.00, 'NONE', 0.00,  NULL, 0.00,      TRUE, 0.00,  1399000.00),
(100051, 10005, 1001, 'GEOX-SP-001', 'GEOX Nebula Man Black 42',                NULL, -1.000, 2499000.00, 'NONE', 0.00,  2299000.00, 'NONE', 0.00,  NULL, 0.00,      TRUE, 0.00, -2299000.00),
(100061, 10006, 1014, 'COH-TS-001',  'Coach Tabby Shoulder Bag 26 Chalk',       1,     1.000, 8999000.00, 'NONE', 0.00,  8999000.00, 'NONE', 0.00,  NULL, 0.00,      TRUE, 0.00,  8999000.00),
(100062, 10006, 4001, 'LNC-SK-001',  'Lancome Advanced Genifique Serum 50ml',   NULL,  1.000, 2150000.00, 'NONE', 0.00,  2150000.00, 'NONE', 0.00,  10,   322500.00, TRUE, 0.00,  1827500.00),
(100071, 10007, 4003, 'SKI-SK-001',  'SK-II Facial Treatment Essence 230ml',    2,     1.000, 3450000.00, 'NONE', 0.00,  3450000.00, 'NONE', 0.00,  NULL, 0.00,      TRUE, 0.00,  3450000.00),
(100072, 10007, 6003, 'NSP-HM-001',  'Nespresso Essenza Mini Coffee Machine',   5,     1.000, 2799000.00, 'NONE', 0.00,  2799000.00, 'NONE', 0.00,  9,    250000.00, TRUE, 0.00,  2549000.00),
(100081, 10008, 2001, 'SAM-LG-001',  'Samsonite Cosmolite Spinner 55cm Black',  NULL,  1.000, 7499000.00, 'NONE', 0.00,  7499000.00, 'NONE', 0.00,  6,    150000.00, TRUE, 0.00,  7349000.00),
(100091, 10009, 1007, 'CLK-SP-001',  'Clarks Wallabee Maple Suede 42',          1,     1.000, 2899000.00, 'NONE', 0.00,  2899000.00, 'NONE', 0.00,  11,   289900.00, TRUE, 0.00,  2609100.00)
ON CONFLICT (tx_item_id) DO NOTHING;

INSERT INTO sales_tx_payment (tx_payment_id, tx_id, paymentmethod_id, device_id, amount, reference_no, paid_at) VALUES
(100011, 10001, 1, NULL, 2299000.00,  NULL,          CURRENT_DATE - INTERVAL '1 day' + TIME '11:15:00'),
(100021, 10002, 2, 1,    2069100.00,  'APPR-882910', CURRENT_DATE + TIME '10:20:00'),
(100031, 10003, 1, NULL, 1298000.00,  NULL,          CURRENT_DATE + TIME '11:05:00'),
(100032, 10003, 4, 3,    2000000.00,  'QRIS-991023', CURRENT_DATE + TIME '11:05:30'),
(100051, 10005, 1, NULL,-2299000.00,  'RET-10001',   CURRENT_DATE + TIME '12:10:00'),
(100061, 10006, 2, 7,   10826500.00,  'APPR-774120', CURRENT_DATE + TIME '13:15:10'),
(100071, 10007, 4, 6,    5999000.00,  'QRIS-552319', CURRENT_DATE + TIME '14:05:15'),
(100081, 10008, 2, 15,   7349000.00,  'APPR-339011', CURRENT_DATE + TIME '14:40:12'),
(100091, 10009, 2, 1,    2609100.00,  'APPR-445201', CURRENT_DATE + TIME '15:10:05')
ON CONFLICT (tx_payment_id) DO NOTHING;

INSERT INTO audit_log (audit_id, site_id, terminal_id, user_id, action, entity_name, entity_id, reason, created_at) VALUES
(1, 1, 1, 3, 'CLOSE_SHIFT', 'shift',    '1',     'Tutup shift sore sesuai kas fisik', CURRENT_DATE - INTERVAL '1 day' + TIME '17:05:00'),
(2, 1, 1, 2, 'VOID_TX',     'sales_tx', '10004', 'Salah input ukuran sepatu',         CURRENT_DATE + TIME '11:30:00'),
(3, 1, 1, 2, 'RETURN_TX',   'sales_tx', '10005', 'Tukar ukuran 42 ke 43',             CURRENT_DATE + TIME '12:10:00'),
(4, 5, 8, 2, 'PRICE_CHECK', 'sku',      '1014',  'Verifikasi harga site JKT03',     CURRENT_DATE + TIME '13:10:00')
ON CONFLICT (audit_id) DO NOTHING;

-- ============================================================================
-- 11. Sinkronisasi Sequence Auto-Increment
-- ============================================================================
SELECT setval('partner_id_seq',       GREATEST(COALESCE((SELECT MAX(partner_id) FROM partner), 1), 1), true);
SELECT setval('site_id_seq',          GREATEST(COALESCE((SELECT MAX(site_id) FROM site), 1), 1), true);
SELECT setval('user_id_seq',          GREATEST(COALESCE((SELECT MAX(user_id) FROM "user"), 1), 1), true);
SELECT setval('salesperson_id_seq',   GREATEST(COALESCE((SELECT MAX(salesperson_id) FROM salesperson), 1), 1), true);
SELECT setval('customer_id_seq',      GREATEST(COALESCE((SELECT MAX(customer_id) FROM customer), 1), 1), true);
SELECT setval('paymentmethod_id_seq', GREATEST(COALESCE((SELECT MAX(paymentmethod_id) FROM paymentmethod), 1), 1), true);
SELECT setval('device_id_seq',        GREATEST(COALESCE((SELECT MAX(device_id) FROM device), 1), 1), true);
SELECT setval('binset_id_seq',        GREATEST(COALESCE((SELECT MAX(binset_id) FROM binset), 1), 1), true);
SELECT setval('gro_id_seq',           GREATEST(COALESCE((SELECT MAX(gro_id) FROM gro), 1), 1), true);
SELECT setval('ctg_id_seq',           GREATEST(COALESCE((SELECT MAX(ctg_id) FROM ctg), 1), 1), true);
SELECT setval('sku_sync_version_seq', GREATEST(COALESCE((SELECT MAX(sync_version) FROM sku), 1), 1), true);

COMMIT;
