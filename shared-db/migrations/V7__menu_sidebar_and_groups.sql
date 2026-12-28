-- ============================================================================
-- V7: Dynamic Menu Sidebar, Menu Groups & Role Menu Integrity
-- ============================================================================

CREATE SEQUENCE IF NOT EXISTS menu_group_id_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS menu_id_seq START WITH 1 INCREMENT BY 1;

-- 1. Tabel menu_group
CREATE TABLE menu_group (
    group_id         SMALLINT PRIMARY KEY DEFAULT nextval('menu_group_id_seq'),
    group_code       VARCHAR(30) NOT NULL UNIQUE,
    group_name       VARCHAR(60) NOT NULL,
    icon_class       VARCHAR(50),
    sort_order       SMALLINT NOT NULL DEFAULT 100,
    is_collapsible   BOOLEAN NOT NULL DEFAULT TRUE,
    default_expanded BOOLEAN NOT NULL DEFAULT FALSE,
    is_active        BOOLEAN NOT NULL DEFAULT TRUE
);

COMMENT ON TABLE menu_group IS 'Kelompok menu sidebar pada pos-admin untuk pengelompokan dan urutan navigasi.';
COMMENT ON COLUMN menu_group.group_id IS 'Primary key kelompok menu.';
COMMENT ON COLUMN menu_group.group_code IS 'Kode unik internal kelompok menu.';
COMMENT ON COLUMN menu_group.group_name IS 'Nama kelompok yang tampil pada header sidebar.';
COMMENT ON COLUMN menu_group.icon_class IS 'Class ikon Bootstrap Icons (pola bi-*).';
COMMENT ON COLUMN menu_group.sort_order IS 'Urutan tampil kelompok di sidebar (semakin kecil semakin atas).';
COMMENT ON COLUMN menu_group.is_collapsible IS 'Menentukan apakah kelompok dapat di-expand atau collapse.';
COMMENT ON COLUMN menu_group.default_expanded IS 'Status awal expand kelompok saat pertama kali dibuka.';
COMMENT ON COLUMN menu_group.is_active IS 'Status aktif kelompok; FALSE menyembunyikan seluruh kelompok dari sidebar.';

-- 2. Tabel menu_item
CREATE TABLE menu_item (
    menu_id            SMALLINT PRIMARY KEY DEFAULT nextval('menu_id_seq'),
    menu_key           VARCHAR(50) NOT NULL UNIQUE,
    menu_label         VARCHAR(80) NOT NULL,
    icon_class         VARCHAR(50),
    group_id           SMALLINT REFERENCES menu_group(group_id) ON DELETE RESTRICT,
    sort_order         SMALLINT NOT NULL DEFAULT 100,
    is_admin_mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    is_active          BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_menu_item_group_sort ON menu_item (group_id, sort_order, menu_id);

COMMENT ON TABLE menu_item IS 'Master item menu sidebar pos-admin beserta referensi kelompok, urutan, dan proteksi ADMIN.';
COMMENT ON COLUMN menu_item.menu_id IS 'Primary key menu sidebar.';
COMMENT ON COLUMN menu_item.menu_key IS 'Key teknis yang terhubung ke file view/JS modul.';
COMMENT ON COLUMN menu_item.menu_label IS 'Label menu yang tampil di sidebar dan judul halaman.';
COMMENT ON COLUMN menu_item.icon_class IS 'Class ikon Bootstrap Icons (pola bi-*).';
COMMENT ON COLUMN menu_item.group_id IS 'Referensi ke menu_group (NULL berarti pinned di atas tanpa kelompok).';
COMMENT ON COLUMN menu_item.sort_order IS 'Urutan tampil menu di dalam kelompoknya atau area pinned.';
COMMENT ON COLUMN menu_item.is_admin_mandatory IS 'Jika TRUE, menu wajib selalu dimiliki oleh role ADMIN dan tidak dapat dinonaktifkan.';
COMMENT ON COLUMN menu_item.is_active IS 'Status aktif tampil menu secara global.';

-- 3. Seed 6 kelompok menu awal
INSERT INTO menu_group (group_code, group_name, icon_class, sort_order, is_collapsible, default_expanded, is_active)
VALUES
    ('TRANSACTION', 'Operasional', 'bi-receipt', 10, TRUE, TRUE, TRUE),
    ('MASTER_PRODUCT', 'Master Produk', 'bi-box-seam', 20, TRUE, FALSE, TRUE),
    ('STORE_POS', 'Toko & Perangkat', 'bi-shop', 30, TRUE, FALSE, TRUE),
    ('PROMO_PRICE', 'Promo & Harga', 'bi-tags', 40, TRUE, FALSE, TRUE),
    ('PEOPLE_ACCESS', 'Pengguna & Akses', 'bi-shield-lock', 50, TRUE, FALSE, TRUE),
    ('REPORT_AUDIT', 'Laporan & Audit', 'bi-bar-chart-line', 60, TRUE, FALSE, TRUE)
ON CONFLICT (group_code) DO NOTHING;

-- 4. Seed 26 menu (25 eksisting + menusidebar)
INSERT INTO menu_item (menu_key, menu_label, icon_class, group_id, sort_order, is_admin_mandatory, is_active)
VALUES
    -- Pinned
    ('dashboard', 'Dashboard', 'bi-speedometer2', NULL, 10, TRUE, TRUE),
    -- Operasional
    ('sales', 'Sales', 'bi-receipt', (SELECT group_id FROM menu_group WHERE group_code = 'TRANSACTION'), 10, FALSE, TRUE),
    ('shift', 'Shift', 'bi-clock-history', (SELECT group_id FROM menu_group WHERE group_code = 'TRANSACTION'), 20, FALSE, TRUE),
    -- Master Produk
    ('unit', 'Unit', 'bi-diagram-3', (SELECT group_id FROM menu_group WHERE group_code = 'MASTER_PRODUCT'), 10, FALSE, TRUE),
    ('partner', 'Partner', 'bi-briefcase', (SELECT group_id FROM menu_group WHERE group_code = 'MASTER_PRODUCT'), 20, FALSE, TRUE),
    ('brand', 'Brand', 'bi-award', (SELECT group_id FROM menu_group WHERE group_code = 'MASTER_PRODUCT'), 30, FALSE, TRUE),
    ('group', 'Group', 'bi-collection', (SELECT group_id FROM menu_group WHERE group_code = 'MASTER_PRODUCT'), 40, FALSE, TRUE),
    ('category', 'Category', 'bi-grid', (SELECT group_id FROM menu_group WHERE group_code = 'MASTER_PRODUCT'), 50, FALSE, TRUE),
    ('season', 'Season', 'bi-calendar2-week', (SELECT group_id FROM menu_group WHERE group_code = 'MASTER_PRODUCT'), 60, FALSE, TRUE),
    ('sku', 'Master SKU', 'bi-box-seam', (SELECT group_id FROM menu_group WHERE group_code = 'MASTER_PRODUCT'), 70, FALSE, TRUE),
    -- Toko & Perangkat
    ('site', 'Site', 'bi-shop', (SELECT group_id FROM menu_group WHERE group_code = 'STORE_POS'), 10, FALSE, TRUE),
    ('sitetype', 'Site Type', 'bi-shop-window', (SELECT group_id FROM menu_group WHERE group_code = 'STORE_POS'), 20, FALSE, TRUE),
    ('sitegrade', 'Site Grade', 'bi-bar-chart-steps', (SELECT group_id FROM menu_group WHERE group_code = 'STORE_POS'), 30, FALSE, TRUE),
    ('terminal', 'Terminal', 'bi-pc-display', (SELECT group_id FROM menu_group WHERE group_code = 'STORE_POS'), 40, FALSE, TRUE),
    ('paymentmethod', 'Payment Method', 'bi-credit-card-2-front', (SELECT group_id FROM menu_group WHERE group_code = 'STORE_POS'), 50, FALSE, TRUE),
    ('binset', 'BIN Set', 'bi-credit-card-2-back', (SELECT group_id FROM menu_group WHERE group_code = 'STORE_POS'), 60, FALSE, TRUE),
    ('device', 'Device', 'bi-hdd-network', (SELECT group_id FROM menu_group WHERE group_code = 'STORE_POS'), 70, FALSE, TRUE),
    -- Promo & Harga
    ('promoitem', 'Promo Item', 'bi-tags', (SELECT group_id FROM menu_group WHERE group_code = 'PROMO_PRICE'), 10, FALSE, TRUE),
    ('sitePrice', 'Harga per Site', 'bi-cash-coin', (SELECT group_id FROM menu_group WHERE group_code = 'PROMO_PRICE'), 20, FALSE, TRUE),
    -- Pengguna & Akses
    ('user', 'User', 'bi-people', (SELECT group_id FROM menu_group WHERE group_code = 'PEOPLE_ACCESS'), 10, TRUE, TRUE),
    ('role', 'Role', 'bi-shield-lock', (SELECT group_id FROM menu_group WHERE group_code = 'PEOPLE_ACCESS'), 20, TRUE, TRUE),
    ('menusidebar', 'Menu Sidebar', 'bi-layout-sidebar-inset', (SELECT group_id FROM menu_group WHERE group_code = 'PEOPLE_ACCESS'), 30, TRUE, TRUE),
    ('salesperson', 'Salesperson', 'bi-person-badge', (SELECT group_id FROM menu_group WHERE group_code = 'PEOPLE_ACCESS'), 40, FALSE, TRUE),
    ('customer', 'Customer', 'bi-person-vcard', (SELECT group_id FROM menu_group WHERE group_code = 'PEOPLE_ACCESS'), 50, FALSE, TRUE),
    -- Laporan & Audit
    ('report', 'Laporan', 'bi-bar-chart-line', (SELECT group_id FROM menu_group WHERE group_code = 'REPORT_AUDIT'), 10, FALSE, TRUE),
    ('auditLog', 'Audit Log', 'bi-journal-text', (SELECT group_id FROM menu_group WHERE group_code = 'REPORT_AUDIT'), 20, FALSE, TRUE)
ON CONFLICT (menu_key) DO NOTHING;

-- 5. Pastikan role ADMIN memiliki semua menu (termasuk menusidebar) dan jaga integritas FK role_menu
INSERT INTO role_menu (role_id, menu_key)
SELECT r.role_id, m.menu_key
FROM role r
CROSS JOIN menu_item m
WHERE UPPER(r.role_code) = 'ADMIN'
ON CONFLICT DO NOTHING;

DELETE FROM role_menu rm
WHERE NOT EXISTS (SELECT 1 FROM menu_item m WHERE m.menu_key = rm.menu_key);

ALTER TABLE role_menu
    ADD CONSTRAINT fk_role_menu_menu_key
    FOREIGN KEY (menu_key) REFERENCES menu_item(menu_key) ON DELETE CASCADE;
