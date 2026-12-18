-- seed_dev.sql — Sample development data for Enterprise POS System (PostgreSQL 18)

-- 0. Units (Unit Bisnis) & Brands
INSERT INTO unit (unit_id, unit_code, unit_name, description, is_active, sync_version) VALUES
(1, 'UNIT-FSH', 'Metro Fashion & Footwear', 'Unit bisnis sepatu, sandal, tas, dan fashion utama', TRUE, 1),
(2, 'UNIT-LFS', 'Metro Lifestyle & Travel', 'Unit bisnis koper, perlengkapan travel, dan aksesoris gaya hidup', TRUE, 2),
(3, 'UNIT-OUT', 'Metro Outlet Clearance', 'Unit bisnis khusus bazaar dan clearance outlet', FALSE, 3)
ON CONFLICT (unit_id) DO NOTHING;

INSERT INTO brand (brand_id, brand_code, brand_name, unit_id, is_active) VALUES
(101, 'GEOX', 'GEOX', 1, TRUE),
(102, 'CLARKS', 'Clarks Originals', 1, TRUE),
(201, 'SAMSONITE', 'Samsonite Travel', 2, TRUE)
ON CONFLICT (brand_id) DO NOTHING;

-- 1. Sites (Cabang) — 1 Unit memiliki banyak Site
INSERT INTO site (site_id, site_code, site_name, unit_id, is_active) VALUES
(1, 'JKT01', 'Metro Pondok Indah', 1, TRUE),
(2, 'JKT02', 'Metro Gandaria City', 1, TRUE),
(3, 'BDG01', 'Metro Trans Studio Bandung', 1, TRUE),
(4, 'SBY01', 'Metro Tunjungan Plaza Surabaya', 2, TRUE)
ON CONFLICT (site_id) DO NOTHING;

-- 2. Terminals
INSERT INTO terminal (terminal_id, terminal_code, site_id, terminal_name, is_active) VALUES
(1, 'T01', 1, 'Kasir Utama 1 - JKT01', TRUE),
(2, 'T02', 1, 'Kasir Utama 2 - JKT01', TRUE),
(3, 'T03', 2, 'Kasir Utama 1 - JKT02', TRUE),
(4, 'T04', 3, 'Kasir Utama 1 - BDG01', TRUE)
ON CONFLICT (terminal_id) DO NOTHING;

-- 3. Payment Methods
INSERT INTO paymentmethod (paymentmethod_id, paymentmethod_code, paymentmethod_name, is_active) VALUES
(1, 'CASH', 'Tunai', TRUE),
(2, 'EDC_BCA', 'Kartu Debit/Kredit BCA', TRUE),
(3, 'EDC_MANDIRI', 'Kartu Debit/Kredit Mandiri', TRUE),
(4, 'QRIS', 'QRIS', TRUE),
(5, 'VOUCHER', 'Voucher Belanja', TRUE)
ON CONFLICT (paymentmethod_id) DO NOTHING;

-- 4. Devices (EDC & QRIS)
INSERT INTO device (device_id, device_code, device_name, site_id, paymentmethod_id, is_active) VALUES
(1, 'EDC-JKT01-01', 'EDC BCA Kasir 1 JKT01', 1, 2, TRUE),
(2, 'EDC-JKT01-02', 'EDC Mandiri Kasir 2 JKT01', 1, 3, TRUE),
(3, 'QRIS-JKT02-01', 'QRIS Static JKT02', 2, 4, TRUE),
(4, 'EDC-BDG01-01', 'EDC BCA Kasir 1 BDG01', 3, 2, TRUE)
ON CONFLICT (device_id) DO NOTHING;

-- 5. Channels & Transaction Statuses
INSERT INTO channel (channel_id, channel_code, channel_name) VALUES
(1, 'POS', 'Point of Sale'),
(2, 'ONLINE', 'E-Commerce')
ON CONFLICT (channel_id) DO NOTHING;

INSERT INTO txstatus (txstatus_id, txstatus_code, txstatus_name) VALUES
(1, 'PAID', 'Lunas'),
(2, 'VOID', 'Dibatalkan'),
(3, 'RETURN', 'Retur')
ON CONFLICT (txstatus_id) DO NOTHING;

-- 6. Roles & Users
INSERT INTO role (role_id, role_code, role_name) VALUES
(1, 'ADMIN', 'Administrator'),
(2, 'SUPERVISOR', 'Supervisor'),
(3, 'CASHIER', 'Kasir')
ON CONFLICT (role_id) DO NOTHING;

INSERT INTO "user" (user_id, username, full_name, role_id, password_hash, pin_hash, is_active) VALUES
(1, 'admin', 'Administrator', 1, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', NULL, TRUE),
(2, 'spv01', 'Supervisor Toko', 2, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(3, 'kasir01', 'Kasir JKT01', 3, NULL, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE),
(4, 'spv02', 'Supervisor Lifestyle', 2, '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', '$2a$10$G1hX8QRIbeUCT71XjHzOGuPj6Pq5Pp/f4WaRO0p0KqcaJpZUuMH56', TRUE)
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO user_unit (user_id, unit_id) VALUES
(1, 1),
(1, 2),
(2, 1),
(2, 2),
(3, 1),
(4, 2)
ON CONFLICT (user_id, unit_id) DO NOTHING;

-- 7. Master SKU — Brand GEOX (101), CLARKS (102), SAMSONITE (201)
INSERT INTO sku (
    sku_id, sku_isdisabled, sku_code, sku_name, product_code, variance_code, skuopt_code,
    brand_id, origro, orictg, gro_id, ctg_id, sea_id,
    sellprice, disctype, discvalue, is_taxable, sync_version
) VALUES
(1001, FALSE, 'GEOX-SP-001', 'GEOX Nebula Man Black 42', 'NEBULA', 'BLACK', '42', 101, 'FOOTWEAR', 'SEPATU', 10, 101, 1, 2499000.00, 'NONE', 0.00, TRUE, 1),
(1002, FALSE, 'GEOX-SP-002', 'GEOX Spherica Woman White 38', 'SPHERICA', 'WHITE', '38', 101, 'FOOTWEAR', 'SEPATU', 10, 101, 1, 2299000.00, 'RATE', 10.00, TRUE, 2),
(1003, FALSE, 'GEOX-SD-001', 'GEOX Strada Man Brown 41', 'STRADA', 'BROWN', '41', 101, 'FOOTWEAR', 'SANDAL', 10, 102, 1, 1399000.00, 'NONE', 0.00, TRUE, 3),
(1004, FALSE, 'GEOX-SD-002', 'GEOX Brionia Woman Beige 37', 'BRIONIA', 'BEIGE', '37', 101, 'FOOTWEAR', 'SANDAL', 10, 102, 1, 1499000.00, 'VALUE', 100000.00, TRUE, 4),
(1005, FALSE, 'GEOX-TS-001', 'GEOX Urban Backpack Black', 'URBAN-BP', 'BLACK', 'OS', 101, 'BAGS', 'TAS', 20, 201, 1, 1899000.00, 'NONE', 0.00, TRUE, 5),
(1006, FALSE, 'GEOX-TS-002', 'GEOX Classic Tote Bag Navy', 'CLASSIC-TB', 'NAVY', 'OS', 101, 'BAGS', 'TAS', 20, 201, 1, 1699000.00, 'RATE', 15.00, TRUE, 6),
(1007, FALSE, 'CLK-SP-001', 'Clarks Wallabee Maple Suede 42', 'WALLABEE', 'MAPLE', '42', 102, 'FOOTWEAR', 'SEPATU', 10, 101, 1, 2899000.00, 'NONE', 0.00, TRUE, 7),
(1008, FALSE, 'CLK-SD-001', 'Clarks Nature Sandal Dark Tan 41', 'NATURE-SD', 'DARK-TAN', '41', 102, 'FOOTWEAR', 'SANDAL', 10, 102, 1, 1599000.00, 'RATE', 5.00, TRUE, 8),
(2001, FALSE, 'SAM-LG-001', 'Samsonite Cosmolite Spinner 55cm Black', 'COSMOLITE', 'BLACK', '55CM', 201, 'LUGGAGE', 'KOPER', 30, 301, 1, 7499000.00, 'NONE', 0.00, TRUE, 9),
(2002, FALSE, 'SAM-BP-001', 'Samsonite Biz2Go Daypack Grey', 'BIZ2GO', 'GREY', 'OS', 201, 'BAGS', 'TAS', 20, 201, 1, 2599000.00, 'VALUE', 150000.00, TRUE, 10)
ON CONFLICT (sku_id) DO NOTHING;

-- 8. Multi-Barcode untuk SKU
INSERT INTO sku_barcode (barcode_id, sku_id, brand_id, barcode, is_primary, sync_version, is_active) VALUES
(1, 1001, 101, '8050036100011', TRUE, 1, TRUE),
(2, 1001, 101, 'GEOX-SP-001-42', FALSE, 2, TRUE),
(3, 1002, 101, '8050036100028', TRUE, 3, TRUE),
(4, 1003, 101, '8050036100035', TRUE, 4, TRUE),
(5, 1004, 101, '8050036100042', TRUE, 5, TRUE),
(6, 1005, 101, '8050036100059', TRUE, 6, TRUE),
(7, 1005, 101, 'GEOX-TS-001-OS', FALSE, 7, TRUE),
(8, 1006, 101, '8050036100066', TRUE, 8, TRUE),
(9, 1007, 102, '5059304000011', TRUE, 9, TRUE),
(10, 1008, 102, '5059304000028', TRUE, 10, TRUE),
(11, 2001, 201, '5400520100016', TRUE, 11, TRUE),
(12, 2002, 201, '5400520100023', TRUE, 12, TRUE)
ON CONFLICT (barcode_id) DO NOTHING;

-- 9. Harga Khusus Cabang (sku_branch_price)
INSERT INTO sku_branch_price (
    site_id, sku_id, sellprice, disctype, discvalue, effective_from, effective_to, sync_version
) VALUES
(1, 1001, 2299000.00, 'NONE', 0.00, '2026-01-01 00:00:00', '2026-12-31 23:59:59', 10),
(3, 1005, 1799000.00, 'VALUE', 50000.00, '2026-01-01 00:00:00', '2026-12-31 23:59:59', 11)
ON CONFLICT (site_id, sku_id, effective_from) DO NOTHING;

-- 10. Terminal Status (Online/Offline & Versi POS)
INSERT INTO terminal_status (terminal_id, last_seen_at, last_sync_at, pos_version) VALUES
(1, CURRENT_TIMESTAMP - INTERVAL '1 minute', CURRENT_TIMESTAMP - INTERVAL '2 minutes', '1.0.0'),
(2, CURRENT_TIMESTAMP - INTERVAL '30 seconds', CURRENT_TIMESTAMP - INTERVAL '1 minute', '1.0.0'),
(3, CURRENT_TIMESTAMP - INTERVAL '2 minutes', CURRENT_TIMESTAMP - INTERVAL '3 minutes', '1.0.0'),
(4, CURRENT_TIMESTAMP - INTERVAL '3 hours', CURRENT_TIMESTAMP - INTERVAL '3 hours', '0.9.9')
ON CONFLICT (terminal_id) DO NOTHING;

-- 11. Customer
INSERT INTO customer (customer_id, customer_code, customer_name, phone, email, is_active) VALUES
(1, 'WALKIN', 'Walk-in Customer', NULL, NULL, TRUE),
(2, 'CUST-001', 'Budi Santoso', '081234567890', 'budi.santoso@example.com', TRUE),
(3, 'CUST-002', 'Siti Rahmawati', '081298765432', 'siti.rahma@example.com', TRUE)
ON CONFLICT (customer_id) DO NOTHING;

-- 12. Salesperson
INSERT INTO salesperson (salesperson_id, salesperson_code, salesperson_name, site_id, is_active) VALUES
(1, 'SPG-01', 'Andi Wijaya', 1, TRUE),
(2, 'SPG-02', 'Dewi Lestari', 2, TRUE),
(3, 'SPG-03', 'Rina Kartika', 3, TRUE)
ON CONFLICT (salesperson_id) DO NOTHING;

-- 13. Site Event (Event / Pameran Cabang)
INSERT INTO siteevent (siteevent_id, site_id, event_code, event_name, start_at, end_at, is_active) VALUES
(1, 1, 'EVT-JKT01-YE26', 'Year-End Sale Pondok Indah', '2026-12-01 00:00:00', '2026-12-31 23:59:59', TRUE),
(2, 3, 'EVT-BDG01-BW26', 'GEOX Brand Week Bandung', '2026-12-10 00:00:00', '2026-12-25 23:59:59', TRUE)
ON CONFLICT (siteevent_id) DO NOTHING;

-- 14. Promo (1 Brand spesifik vs Semua Barang di 1 Unit)
INSERT INTO promo (
    promo_id, promo_code, promo_name, promo_type, unit_id, brand_id,
    start_at, end_at, priority, is_combinable, min_tx_amount,
    discount_type, discount_value, max_discount_amount, valid_days, sync_version, is_active
) VALUES
(1, 'DISC10-FOOTWEAR', 'Diskon 10% Sepatu Pilihan', 'ITEM_DISC', 1, 101, '2026-01-01 00:00:00', '2026-12-31 23:59:59', 10, TRUE, 0.00, 'RATE', 10.00, 500000.00, NULL, 1, TRUE),
(2, 'YE-CASHBACK-100K', 'Potongan Belanja Rp 100.000', 'TX_DISC', 1, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 20, FALSE, 2000000.00, 'VALUE', 100000.00, NULL, NULL, 2, TRUE),
(3, 'BUY2-SANDAL', 'Beli 2 Sandal Gratis Kaos Kaki', 'BUY_X_GET_Y', 1, 101, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 30, FALSE, 0.00, 'FREE_ITEM', 1.00, NULL, '1,2,3,4,5,6,7', 3, TRUE),
(4, 'BUNDLE-TAS-SEPATU', 'Paket Bundling Sepatu + Tas', 'BUNDLE', 1, 101, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 40, FALSE, 0.00, 'VALUE', 300000.00, NULL, NULL, 4, FALSE),
(5, 'ALL-FSH-5PCT', 'Diskon 5% Semua Barang Unit Fashion', 'ITEM_DISC', 1, NULL, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 50, TRUE, 0.00, 'RATE', 5.00, 250000.00, NULL, 5, TRUE),
(6, 'SAM-TRAVEL-150K', 'Potongan Rp 150.000 Produk Samsonite', 'ITEM_DISC', 2, 201, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 15, FALSE, 1500000.00, 'VALUE', 150000.00, NULL, NULL, 6, TRUE)
ON CONFLICT (promo_id) DO NOTHING;

-- 15. Shift Kasir
INSERT INTO shift (shift_id, site_id, terminal_id, cashier_id, opened_at, closed_at, opening_cash, closing_cash, shift_status) VALUES
(1, 1, 1, 3, CURRENT_DATE - INTERVAL '1 day' + TIME '09:00:00', CURRENT_DATE - INTERVAL '1 day' + TIME '17:00:00', 500000.00, 2799000.00, 'CLOSED'),
(2, 1, 1, 3, CURRENT_DATE + TIME '09:00:00', NULL, 500000.00, NULL, 'OPEN'),
(3, 2, 3, 3, CURRENT_DATE + TIME '09:30:00', NULL, 500000.00, NULL, 'OPEN')
ON CONFLICT (shift_id) DO NOTHING;

-- 16. Transaksi Penjualan (sales_tx) — PAID, VOID, RETURN
INSERT INTO sales_tx (
    tx_id, tx_number, site_id, channel_id, siteevent_id, terminal_id, shift_id,
    cashier_id, salesperson_id, customer_id, txstatus_id, ref_tx_id, tx_date,
    gross_amount, discount_amount, tax_amount, net_amount, void_reason, approved_by, pos_version
) VALUES
-- Tx 1: PAID Tunai (kemarin, shift 1)
(10001, 'JKT01-T01-20261217-0001', 1, 1, 1, 1, 1, 3, 1, 2, 1, NULL, CURRENT_DATE - INTERVAL '1 day' + TIME '11:15:00',
 2299000.00, 0.00, 0.00, 2299000.00, NULL, NULL, '1.0.0'),
-- Tx 2: PAID EDC BCA + Promo (hari ini, shift 2)
(10002, 'JKT01-T01-20261218-0001', 1, 1, 1, 1, 2, 3, 1, 3, 1, NULL, CURRENT_DATE + TIME '10:20:00',
 2299000.00, 229900.00, 0.00, 2069100.00, NULL, NULL, '1.0.0'),
-- Tx 3: PAID Split Payment Tunai + QRIS (hari ini, shift 3, JKT02)
(10003, 'JKT02-T03-20261218-0001', 2, 1, NULL, 3, 3, 3, 2, 1, 1, NULL, CURRENT_DATE + TIME '11:05:00',
 3298000.00, 0.00, 0.00, 3298000.00, NULL, NULL, '1.0.0'),
-- Tx 4: VOID (hari ini, shift 2, dibatalkan oleh Supervisor)
(10004, 'JKT01-T01-20261218-0002', 1, 1, NULL, 1, 2, 3, 1, 1, 2, NULL, CURRENT_DATE + TIME '11:30:00',
 1399000.00, 0.00, 0.00, 1399000.00, 'Salah input ukuran sepatu', 2, '1.0.0'),
-- Tx 5: RETURN (hari ini, shift 2, retur dari Tx 10001, disetujui Supervisor)
(10005, 'JKT01-T01-20261218-0003', 1, 1, NULL, 1, 2, 3, 1, 2, 3, 10001, CURRENT_DATE + TIME '12:10:00',
 -2299000.00, 0.00, 0.00, -2299000.00, 'Tukar ukuran 42 ke 43', 2, '1.0.0')
ON CONFLICT (tx_id) DO NOTHING;

-- 17. Detail Item Transaksi (sales_tx_item)
INSERT INTO sales_tx_item (
    tx_item_id, tx_id, sku_id, sku_code, sku_name, qty,
    orisellprice, oridisctype, oridiscvalue, sellprice, disctype, discvalue,
    promo_id, promo_discount, is_taxable, tax_amount, subtotal
) VALUES
(100011, 10001, 1001, 'GEOX-SP-001', 'GEOX Nebula Man Black 42', 1.000, 2499000.00, 'NONE', 0.00, 2299000.00, 'NONE', 0.00, NULL, 0.00, TRUE, 0.00, 2299000.00),
(100021, 10002, 1002, 'GEOX-SP-002', 'GEOX Spherica Woman White 38', 1.000, 2299000.00, 'RATE', 10.00, 2299000.00, 'RATE', 10.00, 1, 229900.00, TRUE, 0.00, 2069100.00),
(100031, 10003, 1003, 'GEOX-SD-001', 'GEOX Strada Man Brown 41', 1.000, 1399000.00, 'NONE', 0.00, 1399000.00, 'NONE', 0.00, NULL, 0.00, TRUE, 0.00, 1399000.00),
(100032, 10003, 1005, 'GEOX-TS-001', 'GEOX Urban Backpack Black', 1.000, 1899000.00, 'NONE', 0.00, 1899000.00, 'NONE', 0.00, NULL, 0.00, TRUE, 0.00, 1899000.00),
(100041, 10004, 1003, 'GEOX-SD-001', 'GEOX Strada Man Brown 41', 1.000, 1399000.00, 'NONE', 0.00, 1399000.00, 'NONE', 0.00, NULL, 0.00, TRUE, 0.00, 1399000.00),
(100051, 10005, 1001, 'GEOX-SP-001', 'GEOX Nebula Man Black 42', -1.000, 2499000.00, 'NONE', 0.00, 2299000.00, 'NONE', 0.00, NULL, 0.00, TRUE, 0.00, -2299000.00)
ON CONFLICT (tx_item_id) DO NOTHING;

-- 18. Pembayaran Transaksi (sales_tx_payment) — Tunai, EDC, QRIS, Split Payment
INSERT INTO sales_tx_payment (tx_payment_id, tx_id, paymentmethod_id, device_id, amount, reference_no, paid_at) VALUES
(100011, 10001, 1, NULL, 2299000.00, NULL, CURRENT_DATE - INTERVAL '1 day' + TIME '11:15:00'),
(100021, 10002, 2, 1, 2069100.00, 'APPR-882910', CURRENT_DATE + TIME '10:20:00'),
(100031, 10003, 1, NULL, 1298000.00, NULL, CURRENT_DATE + TIME '11:05:00'),
(100032, 10003, 4, 3, 2000000.00, 'QRIS-991023', CURRENT_DATE + TIME '11:05:30'),
(100051, 10005, 1, NULL, -2299000.00, 'RET-10001', CURRENT_DATE + TIME '12:10:00')
ON CONFLICT (tx_payment_id) DO NOTHING;

-- 19. Audit Log (Operasi Sensitif)
INSERT INTO audit_log (audit_id, site_id, terminal_id, user_id, action, entity_name, entity_id, reason, created_at) VALUES
(1, 1, 1, 3, 'CLOSE_SHIFT', 'shift', '1', 'Tutup shift sore sesuai kas fisik', CURRENT_DATE - INTERVAL '1 day' + TIME '17:05:00'),
(2, 1, 1, 2, 'VOID_TX', 'sales_tx', '10004', 'Salah input ukuran sepatu', CURRENT_DATE + TIME '11:30:00'),
(3, 1, 1, 2, 'RETURN_TX', 'sales_tx', '10005', 'Tukar ukuran 42 ke 43', CURRENT_DATE + TIME '12:10:00')
ON CONFLICT (audit_id) DO NOTHING;
