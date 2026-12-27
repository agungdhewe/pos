-- V1__init_schema.sql — Consolidated PostgreSQL 18 schema (managed by posadmin Flyway)
-- Merged from V1..V19

-- ============================================================================
-- 1. Master Organisasi, Partner, Brand, Site & RBAC
-- ============================================================================
CREATE SEQUENCE partner_id_seq START 1;

CREATE TABLE partner (
    partner_id   INTEGER PRIMARY KEY DEFAULT nextval('partner_id_seq'),
    partner_name VARCHAR(255) NOT NULL UNIQUE,
    is_active    BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE unit (
    unit_id      INTEGER PRIMARY KEY,
    unit_code    VARCHAR(30) NOT NULL UNIQUE,
    unit_name    VARCHAR(90) NOT NULL,
    description  VARCHAR(255),
    is_active    BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sync_version BIGINT NOT NULL DEFAULT 1
);

CREATE TABLE brand (
    brand_id       INTEGER PRIMARY KEY,
    brand_code     VARCHAR(30) NOT NULL UNIQUE,
    brand_name     VARCHAR(100) NOT NULL,
    unit_id        INTEGER NOT NULL REFERENCES unit(unit_id),
    is_consignment BOOLEAN NOT NULL DEFAULT FALSE,
    partner_id     INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT,
    is_active      BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_brand_consignment_partner CHECK (
        (is_consignment = TRUE AND partner_id IS NOT NULL)
        OR (is_consignment = FALSE AND partner_id IS NULL)
    )
);

CREATE INDEX idx_brand_partner_id ON brand(partner_id);

CREATE SEQUENCE sitetype_id_seq START 1;

CREATE TABLE sitetype (
    sitetype_id   SMALLINT PRIMARY KEY DEFAULT nextval('sitetype_id_seq'),
    sitetype_name VARCHAR(30) NOT NULL UNIQUE
);

CREATE SEQUENCE sitegrade_id_seq START 1;

CREATE TABLE sitegrade (
    sitegrade_id   SMALLINT PRIMARY KEY DEFAULT nextval('sitegrade_id_seq'),
    sitegrade_name VARCHAR(30) NOT NULL UNIQUE
);

CREATE SEQUENCE site_id_seq START 1;

CREATE TABLE site (
    site_id      INTEGER PRIMARY KEY DEFAULT nextval('site_id_seq'),
    site_code    VARCHAR(20) NOT NULL UNIQUE,
    site_name    VARCHAR(100) NOT NULL,
    site_title   VARCHAR(150),
    site_address VARCHAR(500),
    site_phone   VARCHAR(30),
    site_email   VARCHAR(100),
    sitetype_id  SMALLINT NOT NULL DEFAULT 1 REFERENCES sitetype(sitetype_id) ON DELETE RESTRICT,
    sitegrade_id SMALLINT NOT NULL DEFAULT 1 REFERENCES sitegrade(sitegrade_id) ON DELETE RESTRICT,
    is_active    BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sync_version BIGINT NOT NULL DEFAULT 1
);

CREATE INDEX idx_site_sitetype_id ON site(sitetype_id);
CREATE INDEX idx_site_sitegrade_id ON site(sitegrade_id);

CREATE TABLE site_unit (
    site_id INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    unit_id INTEGER NOT NULL REFERENCES unit(unit_id) ON DELETE RESTRICT,
    PRIMARY KEY (site_id, unit_id)
);

CREATE TABLE site_brand (
    site_id  INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    brand_id INTEGER NOT NULL REFERENCES brand(brand_id) ON DELETE RESTRICT,
    PRIMARY KEY (site_id, brand_id)
);

CREATE TABLE role (
    role_id              SMALLINT PRIMARY KEY,
    role_code            VARCHAR(20) NOT NULL UNIQUE,
    role_name            VARCHAR(50) NOT NULL,
    allow_web_login      BOOLEAN NOT NULL DEFAULT FALSE,
    allow_view_item_cost BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE role_menu (
    role_id  SMALLINT    NOT NULL REFERENCES role(role_id) ON DELETE CASCADE,
    menu_key VARCHAR(50) NOT NULL,
    PRIMARY KEY (role_id, menu_key)
);

CREATE SEQUENCE user_id_seq START 1;

CREATE TABLE "user" (
    user_id       BIGINT PRIMARY KEY DEFAULT nextval('user_id_seq'),
    username      VARCHAR(50) NOT NULL UNIQUE,
    full_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(100),
    role_id       SMALLINT NOT NULL REFERENCES role(role_id),
    partner_id    INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT,
    password_hash VARCHAR(255),
    pin_hash      VARCHAR(255),
    sync_version  BIGINT NOT NULL DEFAULT 1,
    is_active     BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMP,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uq_user_email_lower
    ON "user" (LOWER(email))
    WHERE email IS NOT NULL AND email <> '';
CREATE INDEX idx_user_partner_id ON "user"(partner_id);

CREATE TABLE user_unit (
    user_id BIGINT  NOT NULL REFERENCES "user"(user_id) ON DELETE CASCADE,
    unit_id INTEGER NOT NULL REFERENCES unit(unit_id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, unit_id)
);

CREATE TABLE user_site (
    user_id BIGINT  NOT NULL REFERENCES "user"(user_id) ON DELETE CASCADE,
    site_id INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, site_id)
);

-- ============================================================================
-- 2. Reference, Terminal, Payment, BIN, Customer, Salesperson & Event
-- ============================================================================
CREATE TABLE channel (
    channel_id   SMALLINT PRIMARY KEY,
    channel_code VARCHAR(20) NOT NULL UNIQUE,
    channel_name VARCHAR(100) NOT NULL
);

CREATE TABLE txstatus (
    txstatus_id   SMALLINT PRIMARY KEY,
    txstatus_code VARCHAR(20) NOT NULL UNIQUE,
    txstatus_name VARCHAR(100) NOT NULL
);

CREATE TABLE terminal (
    terminal_id   SMALLINT PRIMARY KEY CHECK (terminal_id BETWEEN 0 AND 4095),
    terminal_code VARCHAR(20) NOT NULL UNIQUE,
    site_id       INTEGER NOT NULL REFERENCES site(site_id),
    terminal_name VARCHAR(100) NOT NULL,
    is_active     BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE terminal_status (
    terminal_id  SMALLINT PRIMARY KEY REFERENCES terminal(terminal_id),
    last_seen_at TIMESTAMP,
    last_sync_at TIMESTAMP,
    pos_version  VARCHAR(16)
);

CREATE SEQUENCE paymentmethod_id_seq START 1;

CREATE TABLE paymentmethod (
    paymentmethod_id   SMALLINT PRIMARY KEY DEFAULT nextval('paymentmethod_id_seq'),
    paymentmethod_code VARCHAR(20) NOT NULL UNIQUE,
    paymentmethod_name VARCHAR(100) NOT NULL,
    is_active          BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE SEQUENCE device_id_seq START 1;

CREATE TABLE device (
    device_id        INTEGER PRIMARY KEY DEFAULT nextval('device_id_seq'),
    device_code      VARCHAR(30) NOT NULL UNIQUE,
    device_name      VARCHAR(100) NOT NULL,
    site_id          INTEGER NOT NULL REFERENCES site(site_id),
    paymentmethod_id SMALLINT NOT NULL REFERENCES paymentmethod(paymentmethod_id),
    is_active        BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE SEQUENCE binset_id_seq START 1;

CREATE TABLE binset (
    binset_id   SMALLINT PRIMARY KEY DEFAULT nextval('binset_id_seq'),
    binset_name VARCHAR(60) NOT NULL UNIQUE,
    is_active   BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE bin (
    binset_id  SMALLINT   NOT NULL REFERENCES binset(binset_id) ON DELETE CASCADE,
    bin_number VARCHAR(8) NOT NULL,
    PRIMARY KEY (binset_id, bin_number),
    CONSTRAINT chk_bin_number_digits CHECK (bin_number ~ '^[0-9]{4,8}$')
);

CREATE INDEX idx_bin_number ON bin(bin_number);

CREATE SEQUENCE customer_id_seq START 1;

CREATE TABLE customer (
    customer_id   BIGINT PRIMARY KEY DEFAULT nextval('customer_id_seq'),
    customer_code VARCHAR(30) NOT NULL UNIQUE,
    customer_name VARCHAR(100) NOT NULL,
    gender        VARCHAR(1),
    phone         VARCHAR(30),
    email         VARCHAR(100),
    is_active     BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT chk_customer_gender CHECK (gender IS NULL OR gender IN ('M', 'F'))
);

CREATE SEQUENCE salesperson_id_seq START 1;

CREATE TABLE salesperson (
    salesperson_id   BIGINT PRIMARY KEY DEFAULT nextval('salesperson_id_seq'),
    salesperson_code VARCHAR(30) NOT NULL UNIQUE,
    salesperson_name VARCHAR(100) NOT NULL,
    site_id          INTEGER NOT NULL REFERENCES site(site_id),
    partner_id       INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT,
    is_active        BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sync_version     BIGINT NOT NULL DEFAULT 1
);

CREATE INDEX idx_salesperson_partner_id ON salesperson(partner_id);

CREATE TABLE siteevent (
    siteevent_id BIGINT PRIMARY KEY,
    site_id      INTEGER NOT NULL REFERENCES site(site_id),
    event_code   VARCHAR(30) NOT NULL UNIQUE,
    event_name   VARCHAR(100) NOT NULL,
    start_at     TIMESTAMP NOT NULL,
    end_at       TIMESTAMP NOT NULL,
    is_active    BOOLEAN NOT NULL DEFAULT TRUE
);

-- ============================================================================
-- 3. Promo Item Rules Engine
-- ============================================================================
CREATE TABLE promoitem (
    promoitem_id        BIGINT PRIMARY KEY,
    promoitem_code      VARCHAR(30) NOT NULL UNIQUE,
    promoitem_name      VARCHAR(100) NOT NULL,
    promoitem_type      VARCHAR(30) NOT NULL,
    unit_id             INTEGER REFERENCES unit(unit_id),
    partner_id          INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT,
    start_at            TIMESTAMP NOT NULL,
    end_at              TIMESTAMP NOT NULL,
    priority            INTEGER NOT NULL DEFAULT 100,
    is_combinable       BOOLEAN NOT NULL DEFAULT FALSE,
    min_tx_amount       DECIMAL(15, 2) NOT NULL DEFAULT 0,
    item_match_mode     VARCHAR(20) NOT NULL DEFAULT 'MIX_MATCH',
    trigger_qty         DECIMAL(12, 3) NOT NULL DEFAULT 1.000,
    reward_qty          DECIMAL(12, 3) NOT NULL DEFAULT 0.000,
    discount_type       VARCHAR(15) NOT NULL DEFAULT 'NONE',
    discount_value      DECIMAL(15, 2) NOT NULL DEFAULT 0,
    bundle_price        DECIMAL(15, 2),
    max_discount_amount DECIMAL(15, 2),
    valid_days          VARCHAR(20),
    valid_time_from     TIME,
    valid_time_to       TIME,
    sync_version        BIGINT NOT NULL DEFAULT 1,
    is_active           BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE INDEX idx_promoitem_partner_id ON promoitem(partner_id);

CREATE TABLE promoitem_site (
    promoitem_id BIGINT  NOT NULL REFERENCES promoitem(promoitem_id) ON DELETE CASCADE,
    site_id      INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    PRIMARY KEY (promoitem_id, site_id)
);

CREATE TABLE promoitem_brand (
    promoitem_id BIGINT  NOT NULL REFERENCES promoitem(promoitem_id) ON DELETE CASCADE,
    brand_id     INTEGER NOT NULL REFERENCES brand(brand_id) ON DELETE RESTRICT,
    PRIMARY KEY (promoitem_id, brand_id)
);

CREATE INDEX idx_promoitem_brand_brand_id ON promoitem_brand(brand_id);

CREATE TABLE promoitem_target (
    promoitem_target_id BIGINT PRIMARY KEY,
    promoitem_id        BIGINT NOT NULL REFERENCES promoitem(promoitem_id) ON DELETE CASCADE,
    target_type         VARCHAR(20) NOT NULL CHECK (target_type IN ('UNIT', 'BRAND', 'CATEGORY', 'SKU')),
    target_code         VARCHAR(100) NOT NULL,
    min_qty             DECIMAL(12, 3) NOT NULL DEFAULT 1,
    item_role           VARCHAR(15) NOT NULL DEFAULT 'TRIGGER' CHECK (item_role IN ('TRIGGER', 'REWARD'))
);

CREATE TABLE promoitem_tier (
    promoitem_tier_id BIGINT PRIMARY KEY,
    promoitem_id      BIGINT NOT NULL REFERENCES promoitem(promoitem_id) ON DELETE CASCADE,
    min_qty           DECIMAL(12, 3) NOT NULL DEFAULT 1,
    customer_tier     VARCHAR(30) NOT NULL DEFAULT 'ALL',
    discount_type     VARCHAR(15) NOT NULL DEFAULT 'RATE',
    discount_value    DECIMAL(15, 2) NOT NULL DEFAULT 0
);

-- ============================================================================
-- 4. Master SKU & Branch Pricing
-- ============================================================================
CREATE SEQUENCE sku_sync_version_seq START 1;

CREATE TABLE sku (
    sku_id            BIGINT PRIMARY KEY,
    sku_isdisabled    BOOLEAN NOT NULL DEFAULT FALSE,
    sku_code          VARCHAR(100),
    sku_name          VARCHAR(255),
    product_code      VARCHAR(100) NOT NULL DEFAULT '',
    variance_code     VARCHAR(100) NOT NULL DEFAULT '',
    skuopt_code       VARCHAR(100) NOT NULL DEFAULT '',
    brand_id          INTEGER REFERENCES brand(brand_id),
    is_consignment    BOOLEAN NOT NULL DEFAULT FALSE,
    partner_id        INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT,
    origro            VARCHAR(100),
    orictg            VARCHAR(100),
    gro_id            INTEGER,
    ctg_id            INTEGER,
    sea_id            SMALLINT,
    sellprice         DECIMAL(15, 2) NOT NULL DEFAULT 0,
    disctype          VARCHAR(10) NOT NULL DEFAULT 'NONE' CHECK (disctype IN ('NONE', 'VALUE', 'RATE')),
    discvalue         DECIMAL(15, 2) NOT NULL DEFAULT 0 CHECK (discvalue >= 0),
    is_taxable        BOOLEAN NOT NULL DEFAULT TRUE,
    source_updated_at TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sync_version      BIGINT NOT NULL DEFAULT 1,
    synced_at         TIMESTAMP,
    CONSTRAINT uq_sku_brand_code UNIQUE (brand_id, sku_code),
    CONSTRAINT chk_sku_disc_rate CHECK (disctype <> 'RATE' OR discvalue <= 100),
    CONSTRAINT chk_sku_consignment_partner CHECK (
        (is_consignment = TRUE AND partner_id IS NOT NULL)
        OR (is_consignment = FALSE AND partner_id IS NULL)
    )
);

CREATE INDEX idx_sku_sync_version ON sku(sync_version);
CREATE INDEX idx_sku_partner_id ON sku(partner_id);

CREATE TABLE sku_barcode (
    barcode_id   BIGINT PRIMARY KEY,
    sku_id       BIGINT NOT NULL REFERENCES sku(sku_id),
    brand_id     INTEGER,
    barcode      VARCHAR(100) NOT NULL,
    is_primary   BOOLEAN NOT NULL DEFAULT FALSE,
    sync_version BIGINT NOT NULL DEFAULT 1,
    is_active    BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_sku_barcode_brand UNIQUE (brand_id, barcode)
);

CREATE INDEX idx_sku_barcode_sku_id ON sku_barcode(sku_id);
CREATE INDEX idx_sku_barcode_sync_version ON sku_barcode(sync_version);

CREATE TABLE sku_branch_price (
    site_id        INTEGER NOT NULL REFERENCES site(site_id),
    sku_id         BIGINT NOT NULL REFERENCES sku(sku_id),
    sellprice      DECIMAL(15, 2) NOT NULL,
    disctype       VARCHAR(10) NOT NULL DEFAULT 'NONE' CHECK (disctype IN ('NONE', 'VALUE', 'RATE')),
    discvalue      DECIMAL(15, 2) NOT NULL DEFAULT 0 CHECK (discvalue >= 0),
    effective_from TIMESTAMP NOT NULL,
    effective_to   TIMESTAMP NOT NULL,
    sync_version   BIGINT NOT NULL DEFAULT 1,
    updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (site_id, sku_id, effective_from),
    CONSTRAINT chk_branch_disc_rate CHECK (disctype <> 'RATE' OR discvalue <= 100)
);

-- ============================================================================
-- 5. Shift & Immutable Transactions
-- ============================================================================
CREATE TABLE shift (
    shift_id     BIGINT PRIMARY KEY,
    site_id      INTEGER NOT NULL REFERENCES site(site_id),
    terminal_id  SMALLINT NOT NULL REFERENCES terminal(terminal_id),
    cashier_id   BIGINT NOT NULL REFERENCES "user"(user_id),
    opened_at    TIMESTAMP NOT NULL,
    closed_at    TIMESTAMP,
    opening_cash DECIMAL(15, 2) NOT NULL DEFAULT 0,
    closing_cash DECIMAL(15, 2),
    shift_status VARCHAR(20) NOT NULL CHECK (shift_status IN ('OPEN', 'CLOSED'))
);

CREATE TABLE sales_tx (
    tx_id           BIGINT PRIMARY KEY,
    tx_number       VARCHAR(50) NOT NULL,
    site_id         INTEGER NOT NULL REFERENCES site(site_id),
    channel_id      SMALLINT NOT NULL REFERENCES channel(channel_id),
    siteevent_id    BIGINT REFERENCES siteevent(siteevent_id),
    terminal_id     SMALLINT NOT NULL REFERENCES terminal(terminal_id),
    shift_id        BIGINT NOT NULL REFERENCES shift(shift_id),
    cashier_id      BIGINT NOT NULL REFERENCES "user"(user_id),
    salesperson_id  BIGINT REFERENCES salesperson(salesperson_id),
    customer_id     BIGINT REFERENCES customer(customer_id),
    txstatus_id     SMALLINT NOT NULL REFERENCES txstatus(txstatus_id),
    ref_tx_id       BIGINT REFERENCES sales_tx(tx_id),
    tx_date         TIMESTAMP NOT NULL,
    gross_amount    DECIMAL(15, 2) NOT NULL,
    discount_amount DECIMAL(15, 2) NOT NULL DEFAULT 0,
    tax_amount      DECIMAL(15, 2) NOT NULL DEFAULT 0,
    net_amount      DECIMAL(15, 2) NOT NULL,
    void_reason     VARCHAR(255),
    approved_by     BIGINT REFERENCES "user"(user_id),
    pos_version     VARCHAR(16) NOT NULL
);

CREATE TABLE sales_tx_item (
    tx_item_id     BIGINT PRIMARY KEY,
    tx_id          BIGINT NOT NULL REFERENCES sales_tx(tx_id),
    sku_id         BIGINT NOT NULL REFERENCES sku(sku_id),
    sku_code       VARCHAR(100) NOT NULL,
    sku_name       VARCHAR(255) NOT NULL,
    partner_id     INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT,
    qty            DECIMAL(12, 3) NOT NULL,
    orisellprice   DECIMAL(15, 2) NOT NULL,
    oridisctype    VARCHAR(10) NOT NULL DEFAULT 'NONE',
    oridiscvalue   DECIMAL(15, 2) NOT NULL DEFAULT 0,
    sellprice      DECIMAL(15, 2) NOT NULL,
    disctype       VARCHAR(10) NOT NULL DEFAULT 'NONE',
    discvalue      DECIMAL(15, 2) NOT NULL DEFAULT 0,
    promo_id       BIGINT REFERENCES promoitem(promoitem_id),
    promo_discount DECIMAL(15, 2) NOT NULL DEFAULT 0,
    is_taxable     BOOLEAN NOT NULL,
    tax_amount     DECIMAL(15, 2) NOT NULL DEFAULT 0,
    subtotal       DECIMAL(15, 2) NOT NULL
);

CREATE INDEX idx_sales_tx_item_partner_id ON sales_tx_item(partner_id);

CREATE TABLE sales_tx_payment (
    tx_payment_id    BIGINT PRIMARY KEY,
    tx_id            BIGINT NOT NULL REFERENCES sales_tx(tx_id),
    paymentmethod_id SMALLINT NOT NULL REFERENCES paymentmethod(paymentmethod_id),
    device_id        INTEGER REFERENCES device(device_id),
    amount           DECIMAL(15, 2) NOT NULL,
    reference_no     VARCHAR(100),
    paid_at          TIMESTAMP NOT NULL
);

-- ============================================================================
-- 6. Audit Trail
-- ============================================================================
CREATE TABLE audit_log (
    audit_id    BIGINT PRIMARY KEY,
    site_id     INTEGER NOT NULL REFERENCES site(site_id),
    terminal_id SMALLINT NOT NULL REFERENCES terminal(terminal_id),
    user_id     BIGINT NOT NULL REFERENCES "user"(user_id),
    action      VARCHAR(50) NOT NULL,
    entity_name VARCHAR(50) NOT NULL,
    entity_id   VARCHAR(50) NOT NULL,
    reason      VARCHAR(255),
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================================
-- 7. Triggers (Immutability & Role-Partner Validation)
-- ============================================================================
CREATE OR REPLACE FUNCTION prevent_tx_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Transaction table % is immutable; UPDATE and DELETE are not allowed', TG_TABLE_NAME;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_sales_tx_immutable
    BEFORE UPDATE OR DELETE ON sales_tx
    FOR EACH ROW EXECUTE FUNCTION prevent_tx_mutation();

CREATE TRIGGER trg_sales_tx_item_immutable
    BEFORE UPDATE OR DELETE ON sales_tx_item
    FOR EACH ROW EXECUTE FUNCTION prevent_tx_mutation();

CREATE TRIGGER trg_sales_tx_payment_immutable
    BEFORE UPDATE OR DELETE ON sales_tx_payment
    FOR EACH ROW EXECUTE FUNCTION prevent_tx_mutation();

CREATE OR REPLACE FUNCTION validate_user_partner_role()
RETURNS TRIGGER AS $$
DECLARE
    v_role_code VARCHAR(20);
BEGIN
    SELECT role_code INTO v_role_code FROM role WHERE role_id = NEW.role_id;
    IF v_role_code IS NULL THEN
        RAISE EXCEPTION 'Invalid role_id: %', NEW.role_id;
    END IF;

    IF UPPER(v_role_code) = 'PARTNER' AND NEW.partner_id IS NULL THEN
        RAISE EXCEPTION 'User dengan role PARTNER wajib mengisi partner_id';
    ELSIF UPPER(v_role_code) <> 'PARTNER' AND NEW.partner_id IS NOT NULL THEN
        RAISE EXCEPTION 'User dengan role % (bukan PARTNER) tidak boleh mengisi partner_id', v_role_code;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_user_partner_role_check
    BEFORE INSERT OR UPDATE ON "user"
    FOR EACH ROW EXECUTE FUNCTION validate_user_partner_role();

-- ============================================================================
-- 8. System Reference Data (Role, Role Menu, Site Type & Site Grade)
-- ============================================================================
INSERT INTO sitetype (sitetype_id, sitetype_name) VALUES
(1, 'Main Store'),
(2, 'Temporary Store'),
(3, 'Bazar'),
(4, 'Staffsale')
ON CONFLICT (sitetype_id) DO UPDATE
SET sitetype_name = EXCLUDED.sitetype_name;

SELECT setval('sitetype_id_seq', GREATEST(COALESCE((SELECT MAX(sitetype_id) FROM sitetype), 0), 1), true);

INSERT INTO sitegrade (sitegrade_id, sitegrade_name) VALUES
(1, 'A'),
(2, 'B'),
(3, 'C')
ON CONFLICT (sitegrade_id) DO UPDATE
SET sitegrade_name = EXCLUDED.sitegrade_name;

SELECT setval('sitegrade_id_seq', GREATEST(COALESCE((SELECT MAX(sitegrade_id) FROM sitegrade), 0), 1), true);

INSERT INTO role (role_id, role_code, role_name, allow_web_login, allow_view_item_cost) VALUES
(1, 'ADMIN',      'Administrator', TRUE,  TRUE),
(2, 'SUPERVISOR', 'Supervisor',    TRUE,  FALSE),
(3, 'CASHIER',    'Kasir',         FALSE, FALSE),
(4, 'PARTNER',    'Partner',       TRUE,  FALSE),
(5, 'MANAGER',    'Manager',       TRUE,  TRUE)
ON CONFLICT (role_id) DO UPDATE
SET role_code            = EXCLUDED.role_code,
    role_name            = EXCLUDED.role_name,
    allow_web_login      = EXCLUDED.allow_web_login,
    allow_view_item_cost = EXCLUDED.allow_view_item_cost;

INSERT INTO role_menu (role_id, menu_key)
SELECT 1, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'unit', 'partner', 'brand', 'sku',
    'site', 'sitetype', 'sitegrade', 'terminal', 'user',
    'salesperson', 'role', 'promoitem', 'sitePrice', 'report', 'auditLog',
    'customer', 'paymentmethod', 'device', 'shift', 'binset'
]) AS m
ON CONFLICT (role_id, menu_key) DO NOTHING;

INSERT INTO role_menu (role_id, menu_key)
SELECT 2, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'sku', 'terminal', 'salesperson',
    'promoitem', 'sitePrice', 'report', 'auditLog',
    'customer', 'paymentmethod', 'device', 'shift', 'binset'
]) AS m
ON CONFLICT (role_id, menu_key) DO NOTHING;

INSERT INTO role_menu (role_id, menu_key)
SELECT 4, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'brand', 'sku', 'salesperson', 'promoitem', 'report'
]) AS m
ON CONFLICT (role_id, menu_key) DO NOTHING;

INSERT INTO role_menu (role_id, menu_key)
SELECT 5, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'unit', 'partner', 'brand', 'sku',
    'site', 'terminal', 'user', 'salesperson', 'promoitem', 'sitePrice', 'report', 'auditLog',
    'customer', 'paymentmethod', 'device', 'shift', 'binset'
]) AS m
ON CONFLICT (role_id, menu_key) DO NOTHING;

-- ============================================================================
-- 9. Kamus Data (COMMENT ON TABLE & COMMENT ON COLUMN)
-- ============================================================================

-- partner
COMMENT ON TABLE partner IS 'Master partner / principal pemilik barang konsinyasi.';
COMMENT ON COLUMN partner.partner_id IS 'Primary key ID partner.';
COMMENT ON COLUMN partner.partner_name IS 'Nama resmi perusahaan/partner (unik).';
COMMENT ON COLUMN partner.is_active IS 'Status aktif partner.';

-- unit
COMMENT ON TABLE unit IS 'Master unit bisnis (divisi/lini produk, mis. Fashion, Lifestyle, Beauty).';
COMMENT ON COLUMN unit.unit_id IS 'Primary key ID unit bisnis.';
COMMENT ON COLUMN unit.unit_code IS 'Kode unik unit bisnis.';
COMMENT ON COLUMN unit.unit_name IS 'Nama unit bisnis.';
COMMENT ON COLUMN unit.description IS 'Deskripsi singkat unit bisnis.';
COMMENT ON COLUMN unit.is_active IS 'Status aktif unit bisnis.';
COMMENT ON COLUMN unit.updated_at IS 'Waktu terakhir data unit diubah.';
COMMENT ON COLUMN unit.sync_version IS 'Versi sinkronisasi delta ke pos-desktop.';

-- brand
COMMENT ON TABLE brand IS 'Master merek/brand produk yang terhubung ke satu unit bisnis.';
COMMENT ON COLUMN brand.brand_id IS 'Primary key ID brand.';
COMMENT ON COLUMN brand.brand_code IS 'Kode unik brand.';
COMMENT ON COLUMN brand.brand_name IS 'Nama brand.';
COMMENT ON COLUMN brand.unit_id IS 'Referensi unit bisnis pemilik brand.';
COMMENT ON COLUMN brand.is_consignment IS 'Penanda apakah brand berstatus konsinyasi (TRUE wajib memiliki partner_id).';
COMMENT ON COLUMN brand.partner_id IS 'Referensi partner pemilik brand jika is_consignment = TRUE.';
COMMENT ON COLUMN brand.is_active IS 'Status aktif brand.';

-- sitetype
COMMENT ON TABLE sitetype IS 'Master tipe lokasi/toko (Main Store, Temporary Store, Bazar, Staffsale).';
COMMENT ON COLUMN sitetype.sitetype_id IS 'Primary key ID tipe site.';
COMMENT ON COLUMN sitetype.sitetype_name IS 'Nama unik tipe site.';

-- sitegrade
COMMENT ON TABLE sitegrade IS 'Master grade/peringkat lokasi/toko (A, B, C).';
COMMENT ON COLUMN sitegrade.sitegrade_id IS 'Primary key ID grade site.';
COMMENT ON COLUMN sitegrade.sitegrade_name IS 'Nama unik grade site.';

-- site
COMMENT ON TABLE site IS 'Master cabang/toko operasional POS.';
COMMENT ON COLUMN site.site_id IS 'Primary key ID site/cabang.';
COMMENT ON COLUMN site.site_code IS 'Kode unik site (mis. JKT01, BDG01).';
COMMENT ON COLUMN site.site_name IS 'Nama singkat site.';
COMMENT ON COLUMN site.site_title IS 'Nama lengkap/judul resmi toko untuk struk atau tampilan.';
COMMENT ON COLUMN site.site_address IS 'Alamat fisik lengkap site.';
COMMENT ON COLUMN site.site_phone IS 'Nomor telepon kontak site.';
COMMENT ON COLUMN site.site_email IS 'Alamat email kontak site.';
COMMENT ON COLUMN site.sitetype_id IS 'Referensi tipe site.';
COMMENT ON COLUMN site.sitegrade_id IS 'Referensi grade site.';
COMMENT ON COLUMN site.is_active IS 'Status aktif site.';
COMMENT ON COLUMN site.updated_at IS 'Waktu terakhir data site diubah.';
COMMENT ON COLUMN site.sync_version IS 'Versi sinkronisasi delta ke pos-desktop.';

-- site_unit
COMMENT ON TABLE site_unit IS 'Relasi many-to-many antara site dan unit bisnis yang beroperasi di dalamnya.';
COMMENT ON COLUMN site_unit.site_id IS 'Referensi site.';
COMMENT ON COLUMN site_unit.unit_id IS 'Referensi unit bisnis.';

-- site_brand
COMMENT ON TABLE site_brand IS 'Relasi many-to-many brand spesifik per site (kosong berarti semua brand pada unit terpilih).';
COMMENT ON COLUMN site_brand.site_id IS 'Referensi site.';
COMMENT ON COLUMN site_brand.brand_id IS 'Referensi brand.';

-- role
COMMENT ON TABLE role IS 'Master peran pengguna (RBAC) beserta hak akses login web dan lihat harga pokok.';
COMMENT ON COLUMN role.role_id IS 'Primary key ID role.';
COMMENT ON COLUMN role.role_code IS 'Kode unik role (ADMIN, SUPERVISOR, CASHIER, PARTNER, MANAGER, dll.).';
COMMENT ON COLUMN role.role_name IS 'Nama tampilan role.';
COMMENT ON COLUMN role.allow_web_login IS 'Izin login ke aplikasi web back-office pos-admin.';
COMMENT ON COLUMN role.allow_view_item_cost IS 'Izin melihat informasi harga pokok (cost) item.';

-- role_menu
COMMENT ON TABLE role_menu IS 'Pemetaan hak akses menu sidebar pos-admin per role.';
COMMENT ON COLUMN role_menu.role_id IS 'Referensi role.';
COMMENT ON COLUMN role_menu.menu_key IS 'Kunci identifikasi menu pada UI pos-admin.';

-- "user"
COMMENT ON TABLE "user" IS 'Master pengguna sistem (admin, supervisor, kasir, manager, partner).';
COMMENT ON COLUMN "user".user_id IS 'Primary key ID pengguna.';
COMMENT ON COLUMN "user".username IS 'Username unik untuk login.';
COMMENT ON COLUMN "user".full_name IS 'Nama lengkap pengguna.';
COMMENT ON COLUMN "user".email IS 'Alamat email pengguna (unik case-insensitive jika diisi).';
COMMENT ON COLUMN "user".role_id IS 'Referensi role pengguna.';
COMMENT ON COLUMN "user".partner_id IS 'Referensi partner (wajib jika role PARTNER, NULL untuk role lain).';
COMMENT ON COLUMN "user".password_hash IS 'Hash BCrypt password untuk login web/admin.';
COMMENT ON COLUMN "user".pin_hash IS 'Hash BCrypt PIN untuk login/otorisasi kasir & supervisor.';
COMMENT ON COLUMN "user".sync_version IS 'Versi sinkronisasi delta ke pos-desktop.';
COMMENT ON COLUMN "user".is_active IS 'Status aktif pengguna.';
COMMENT ON COLUMN "user".last_login_at IS 'Timestamp login terakhir pengguna.';
COMMENT ON COLUMN "user".created_at IS 'Waktu pembuatan akun pengguna.';
COMMENT ON COLUMN "user".updated_at IS 'Waktu terakhir data pengguna diubah.';

-- user_unit
COMMENT ON TABLE user_unit IS 'Cakupan akses unit bisnis yang dikelola oleh pengguna.';
COMMENT ON COLUMN user_unit.user_id IS 'Referensi pengguna.';
COMMENT ON COLUMN user_unit.unit_id IS 'Referensi unit bisnis.';

-- user_site
COMMENT ON TABLE user_site IS 'Cakupan akses site/cabang yang dikelola oleh pengguna.';
COMMENT ON COLUMN user_site.user_id IS 'Referensi pengguna.';
COMMENT ON COLUMN user_site.site_id IS 'Referensi site.';

-- channel
COMMENT ON TABLE channel IS 'Master saluran transaksi penjualan (POS, ONLINE).';
COMMENT ON COLUMN channel.channel_id IS 'Primary key ID channel.';
COMMENT ON COLUMN channel.channel_code IS 'Kode unik channel.';
COMMENT ON COLUMN channel.channel_name IS 'Nama channel.';

-- txstatus
COMMENT ON TABLE txstatus IS 'Master status transaksi penjualan (PAID, VOID, RETURN).';
COMMENT ON COLUMN txstatus.txstatus_id IS 'Primary key ID status transaksi.';
COMMENT ON COLUMN txstatus.txstatus_code IS 'Kode unik status transaksi.';
COMMENT ON COLUMN txstatus.txstatus_name IS 'Nama status transaksi.';

-- terminal
COMMENT ON TABLE terminal IS 'Master mesin kasir / terminal POS per site (terminal_id 0..4095 dipakai sebagai nodeId TSID).';
COMMENT ON COLUMN terminal.terminal_id IS 'Primary key ID terminal (0..4095).';
COMMENT ON COLUMN terminal.terminal_code IS 'Kode unik terminal (mis. T01).';
COMMENT ON COLUMN terminal.site_id IS 'Referensi site lokasi terminal.';
COMMENT ON COLUMN terminal.terminal_name IS 'Nama deskriptif terminal kasir.';
COMMENT ON COLUMN terminal.is_active IS 'Status aktif terminal.';

-- terminal_status
COMMENT ON TABLE terminal_status IS 'Status heartbeat, sinkronisasi terakhir, dan versi aplikasi tiap terminal POS.';
COMMENT ON COLUMN terminal_status.terminal_id IS 'Primary key sekaligus referensi ke terminal.';
COMMENT ON COLUMN terminal_status.last_seen_at IS 'Waktu terakhir terminal terdeteksi online/heartbeat.';
COMMENT ON COLUMN terminal_status.last_sync_at IS 'Waktu terakhir terminal melakukan sinkronisasi data.';
COMMENT ON COLUMN terminal_status.pos_version IS 'Versi aplikasi pos-desktop yang terpasang pada terminal.';

-- paymentmethod
COMMENT ON TABLE paymentmethod IS 'Master metode pembayaran (Tunai, EDC, QRIS, Voucher, dll.).';
COMMENT ON COLUMN paymentmethod.paymentmethod_id IS 'Primary key ID metode pembayaran.';
COMMENT ON COLUMN paymentmethod.paymentmethod_code IS 'Kode unik metode pembayaran.';
COMMENT ON COLUMN paymentmethod.paymentmethod_name IS 'Nama metode pembayaran.';
COMMENT ON COLUMN paymentmethod.is_active IS 'Status aktif metode pembayaran.';

-- device
COMMENT ON TABLE device IS 'Master perangkat pembayaran eksternal (mesin EDC, QRIS terminal) per site.';
COMMENT ON COLUMN device.device_id IS 'Primary key ID perangkat.';
COMMENT ON COLUMN device.device_code IS 'Kode unik perangkat.';
COMMENT ON COLUMN device.device_name IS 'Nama perangkat.';
COMMENT ON COLUMN device.site_id IS 'Referensi site lokasi perangkat.';
COMMENT ON COLUMN device.paymentmethod_id IS 'Referensi metode pembayaran yang didukung perangkat.';
COMMENT ON COLUMN device.is_active IS 'Status aktif perangkat.';

-- binset
COMMENT ON TABLE binset IS 'Master kelompok Bank Identification Number (BIN) kartu kredit/debit.';
COMMENT ON COLUMN binset.binset_id IS 'Primary key ID kelompok BIN.';
COMMENT ON COLUMN binset.binset_name IS 'Nama unik kelompok BIN.';
COMMENT ON COLUMN binset.is_active IS 'Status aktif kelompok BIN.';

-- bin
COMMENT ON TABLE bin IS 'Daftar awalan 4-8 digit nomor kartu (BIN) dalam suatu binset.';
COMMENT ON COLUMN bin.binset_id IS 'Referensi kelompok binset.';
COMMENT ON COLUMN bin.bin_number IS 'Awalan 4-8 digit numerik nomor kartu.';

-- customer
COMMENT ON TABLE customer IS 'Master data pelanggan/member.';
COMMENT ON COLUMN customer.customer_id IS 'Primary key ID pelanggan.';
COMMENT ON COLUMN customer.customer_code IS 'Kode unik pelanggan.';
COMMENT ON COLUMN customer.customer_name IS 'Nama lengkap pelanggan.';
COMMENT ON COLUMN customer.gender IS 'Jenis kelamin pelanggan (M = Laki-laki, F = Perempuan, NULL = tidak diisi).';
COMMENT ON COLUMN customer.phone IS 'Nomor telepon pelanggan.';
COMMENT ON COLUMN customer.email IS 'Alamat email pelanggan.';
COMMENT ON COLUMN customer.is_active IS 'Status aktif pelanggan.';

-- salesperson
COMMENT ON TABLE salesperson IS 'Master pramuniaga / SPG per site (opsional terikat partner konsinyasi).';
COMMENT ON COLUMN salesperson.salesperson_id IS 'Primary key ID salesperson.';
COMMENT ON COLUMN salesperson.salesperson_code IS 'Kode unik salesperson.';
COMMENT ON COLUMN salesperson.salesperson_name IS 'Nama lengkap salesperson.';
COMMENT ON COLUMN salesperson.site_id IS 'Referensi site penempatan salesperson.';
COMMENT ON COLUMN salesperson.partner_id IS 'Referensi partner jika SPG milik partner konsinyasi.';
COMMENT ON COLUMN salesperson.is_active IS 'Status aktif salesperson.';
COMMENT ON COLUMN salesperson.updated_at IS 'Waktu terakhir data salesperson diubah.';
COMMENT ON COLUMN salesperson.sync_version IS 'Versi sinkronisasi delta ke pos-desktop.';

-- siteevent
COMMENT ON TABLE siteevent IS 'Master acara/event promosi khusus pada suatu site.';
COMMENT ON COLUMN siteevent.siteevent_id IS 'Primary key ID event site.';
COMMENT ON COLUMN siteevent.site_id IS 'Referensi site penyelenggara event.';
COMMENT ON COLUMN siteevent.event_code IS 'Kode unik event.';
COMMENT ON COLUMN siteevent.event_name IS 'Nama event.';
COMMENT ON COLUMN siteevent.start_at IS 'Waktu mulai event.';
COMMENT ON COLUMN siteevent.end_at IS 'Waktu berakhir event.';
COMMENT ON COLUMN siteevent.is_active IS 'Status aktif event.';

-- promoitem
COMMENT ON TABLE promoitem IS 'Master aturan promo item/bundling/transaksi untuk engine promo POS.';
COMMENT ON COLUMN promoitem.promoitem_id IS 'Primary key ID promo item.';
COMMENT ON COLUMN promoitem.promoitem_code IS 'Kode unik promo item.';
COMMENT ON COLUMN promoitem.promoitem_name IS 'Nama promo item.';
COMMENT ON COLUMN promoitem.promoitem_type IS 'Tipe promo (ITEM_DISC, TX_DISC, BUY_X_GET_Y, BUNDLE).';
COMMENT ON COLUMN promoitem.unit_id IS 'Referensi unit bisnis cakupan promo (NULL = semua unit).';
COMMENT ON COLUMN promoitem.partner_id IS 'Referensi partner jika promo khusus SKU konsinyasi partner tertentu.';
COMMENT ON COLUMN promoitem.start_at IS 'Waktu mulai berlakunya promo.';
COMMENT ON COLUMN promoitem.end_at IS 'Waktu berakhirnya promo.';
COMMENT ON COLUMN promoitem.priority IS 'Urutan prioritas evaluasi promo (angka lebih kecil lebih prioritas).';
COMMENT ON COLUMN promoitem.is_combinable IS 'Apakah promo dapat digabung dengan promo lain.';
COMMENT ON COLUMN promoitem.min_tx_amount IS 'Minimal nominal transaksi agar promo berlaku.';
COMMENT ON COLUMN promoitem.item_match_mode IS 'Mode pencocokan target item (MIX_MATCH atau ALL_REQUIRED).';
COMMENT ON COLUMN promoitem.trigger_qty IS 'Jumlah item pemicu minimal untuk memicu promo.';
COMMENT ON COLUMN promoitem.reward_qty IS 'Jumlah item hadiah (untuk tipe BUY_X_GET_Y).';
COMMENT ON COLUMN promoitem.discount_type IS 'Jenis potongan (NONE, RATE, VALUE, FREE_ITEM, BUNDLE_PRICE).';
COMMENT ON COLUMN promoitem.discount_value IS 'Nilai atau persentase potongan promo.';
COMMENT ON COLUMN promoitem.bundle_price IS 'Harga paket tetap untuk tipe BUNDLE_PRICE.';
COMMENT ON COLUMN promoitem.max_discount_amount IS 'Batas maksimal nominal diskon yang diberikan.';
COMMENT ON COLUMN promoitem.valid_days IS 'Daftar hari aktif promo (1=Senin..7=Minggu, dipisah koma).';
COMMENT ON COLUMN promoitem.valid_time_from IS 'Jam mulai harian promo berlaku.';
COMMENT ON COLUMN promoitem.valid_time_to IS 'Jam selesai harian promo berlaku.';
COMMENT ON COLUMN promoitem.sync_version IS 'Versi sinkronisasi delta ke pos-desktop.';
COMMENT ON COLUMN promoitem.is_active IS 'Status aktif promo.';

-- promoitem_site
COMMENT ON TABLE promoitem_site IS 'Pembatasan site berlakunya promoitem (kosong berarti berlaku di semua site).';
COMMENT ON COLUMN promoitem_site.promoitem_id IS 'Referensi promoitem.';
COMMENT ON COLUMN promoitem_site.site_id IS 'Referensi site.';

-- promoitem_brand
COMMENT ON TABLE promoitem_brand IS 'Pembatasan multi-brand berlakunya promoitem (kosong berarti semua brand dalam unit/partner).';
COMMENT ON COLUMN promoitem_brand.promoitem_id IS 'Referensi promoitem.';
COMMENT ON COLUMN promoitem_brand.brand_id IS 'Referensi brand.';

-- promoitem_target
COMMENT ON TABLE promoitem_target IS 'Daftar target SKU/kategori/brand/unit pemicu atau hadiah pada promoitem.';
COMMENT ON COLUMN promoitem_target.promoitem_target_id IS 'Primary key ID target promoitem.';
COMMENT ON COLUMN promoitem_target.promoitem_id IS 'Referensi promoitem.';
COMMENT ON COLUMN promoitem_target.target_type IS 'Tipe target (UNIT, BRAND, CATEGORY, SKU).';
COMMENT ON COLUMN promoitem_target.target_code IS 'Kode target sesuai target_type.';
COMMENT ON COLUMN promoitem_target.min_qty IS 'Kuantitas minimal target.';
COMMENT ON COLUMN promoitem_target.item_role IS 'Peran item dalam promo (TRIGGER atau REWARD).';

-- promoitem_tier
COMMENT ON TABLE promoitem_tier IS 'Aturan diskon bertingkat berdasarkan kuantitas atau tier pelanggan pada promoitem.';
COMMENT ON COLUMN promoitem_tier.promoitem_tier_id IS 'Primary key ID tier promoitem.';
COMMENT ON COLUMN promoitem_tier.promoitem_id IS 'Referensi promoitem.';
COMMENT ON COLUMN promoitem_tier.min_qty IS 'Kuantitas minimal untuk mencapai tier ini.';
COMMENT ON COLUMN promoitem_tier.customer_tier IS 'Segmen/tier pelanggan (ALL, VIP, dll.).';
COMMENT ON COLUMN promoitem_tier.discount_type IS 'Jenis diskon tier (RATE, VALUE).';
COMMENT ON COLUMN promoitem_tier.discount_value IS 'Nilai atau persentase diskon tier.';

-- sku
COMMENT ON TABLE sku IS 'Master produk/SKU beserta harga jual dasar, diskon default, dan status konsinyasi.';
COMMENT ON COLUMN sku.sku_id IS 'Primary key ID SKU.';
COMMENT ON COLUMN sku.sku_isdisabled IS 'Penanda SKU dinonaktifkan dari penjualan.';
COMMENT ON COLUMN sku.sku_code IS 'Kode SKU (unik per brand).';
COMMENT ON COLUMN sku.sku_name IS 'Nama deskriptif SKU.';
COMMENT ON COLUMN sku.product_code IS 'Kode induk produk.';
COMMENT ON COLUMN sku.variance_code IS 'Kode varian (mis. warna).';
COMMENT ON COLUMN sku.skuopt_code IS 'Kode opsi/ukuran (mis. size).';
COMMENT ON COLUMN sku.brand_id IS 'Referensi brand pemilik SKU.';
COMMENT ON COLUMN sku.is_consignment IS 'Penanda apakah SKU berstatus konsinyasi.';
COMMENT ON COLUMN sku.partner_id IS 'Referensi partner pemilik SKU jika is_consignment = TRUE.';
COMMENT ON COLUMN sku.origro IS 'Nama grup produk asal dari sistem sumber.';
COMMENT ON COLUMN sku.orictg IS 'Nama kategori produk asal dari sistem sumber.';
COMMENT ON COLUMN sku.gro_id IS 'ID grup produk.';
COMMENT ON COLUMN sku.ctg_id IS 'ID kategori produk.';
COMMENT ON COLUMN sku.sea_id IS 'ID musim/season koleksi.';
COMMENT ON COLUMN sku.sellprice IS 'Harga jual dasar (default) SKU.';
COMMENT ON COLUMN sku.disctype IS 'Tipe diskon bawaan SKU (NONE, VALUE, RATE).';
COMMENT ON COLUMN sku.discvalue IS 'Nilai atau persentase diskon bawaan SKU.';
COMMENT ON COLUMN sku.is_taxable IS 'Apakah SKU dikenakan pajak.';
COMMENT ON COLUMN sku.source_updated_at IS 'Timestamp pembaruan terakhir dari sistem sumber.';
COMMENT ON COLUMN sku.updated_at IS 'Waktu terakhir data SKU diubah.';
COMMENT ON COLUMN sku.sync_version IS 'Versi sinkronisasi delta ke pos-desktop.';
COMMENT ON COLUMN sku.synced_at IS 'Timestamp sinkronisasi terakhir.';

-- sku_barcode
COMMENT ON TABLE sku_barcode IS 'Daftar barcode (multi-barcode) per SKU dan brand.';
COMMENT ON COLUMN sku_barcode.barcode_id IS 'Primary key ID barcode.';
COMMENT ON COLUMN sku_barcode.sku_id IS 'Referensi SKU.';
COMMENT ON COLUMN sku_barcode.brand_id IS 'ID brand terkait untuk keunikan barcode per brand.';
COMMENT ON COLUMN sku_barcode.barcode IS 'Nilai string barcode.';
COMMENT ON COLUMN sku_barcode.is_primary IS 'Penanda apakah barcode utama SKU.';
COMMENT ON COLUMN sku_barcode.sync_version IS 'Versi sinkronisasi delta ke pos-desktop.';
COMMENT ON COLUMN sku_barcode.is_active IS 'Status aktif barcode.';

-- sku_branch_price
COMMENT ON TABLE sku_branch_price IS 'Harga dan diskon khusus SKU per site dengan periode berlaku.';
COMMENT ON COLUMN sku_branch_price.site_id IS 'Referensi site.';
COMMENT ON COLUMN sku_branch_price.sku_id IS 'Referensi SKU.';
COMMENT ON COLUMN sku_branch_price.sellprice IS 'Harga jual khusus di site.';
COMMENT ON COLUMN sku_branch_price.disctype IS 'Tipe diskon khusus di site (NONE, VALUE, RATE).';
COMMENT ON COLUMN sku_branch_price.discvalue IS 'Nilai atau persentase diskon khusus di site.';
COMMENT ON COLUMN sku_branch_price.effective_from IS 'Waktu mulai berlakunya harga khusus site.';
COMMENT ON COLUMN sku_branch_price.effective_to IS 'Waktu berakhirnya harga khusus site.';
COMMENT ON COLUMN sku_branch_price.sync_version IS 'Versi sinkronisasi delta ke pos-desktop.';
COMMENT ON COLUMN sku_branch_price.updated_at IS 'Waktu terakhir harga khusus site diubah.';

-- shift
COMMENT ON TABLE shift IS 'Catatan buka dan tutup shift kasir pada terminal POS.';
COMMENT ON COLUMN shift.shift_id IS 'Primary key ID shift (TSID).';
COMMENT ON COLUMN shift.site_id IS 'Referensi site tempat shift berlangsung.';
COMMENT ON COLUMN shift.terminal_id IS 'Referensi terminal kasir.';
COMMENT ON COLUMN shift.cashier_id IS 'Referensi kasir yang membuka shift.';
COMMENT ON COLUMN shift.opened_at IS 'Waktu shift dibuka.';
COMMENT ON COLUMN shift.closed_at IS 'Waktu shift ditutup (NULL jika masih OPEN).';
COMMENT ON COLUMN shift.opening_cash IS 'Modal kas awal saat buka shift.';
COMMENT ON COLUMN shift.closing_cash IS 'Total kas akhir saat tutup shift.';
COMMENT ON COLUMN shift.shift_status IS 'Status shift (OPEN atau CLOSED).';

-- sales_tx
COMMENT ON TABLE sales_tx IS 'Header transaksi penjualan POS (bersifat immutable: dilarang UPDATE/DELETE).';
COMMENT ON COLUMN sales_tx.tx_id IS 'Primary key ID transaksi (TSID).';
COMMENT ON COLUMN sales_tx.tx_number IS 'Nomor struk/transaksi yang tercetak.';
COMMENT ON COLUMN sales_tx.site_id IS 'Referensi site transaksi.';
COMMENT ON COLUMN sales_tx.channel_id IS 'Referensi saluran transaksi.';
COMMENT ON COLUMN sales_tx.siteevent_id IS 'Referensi event site jika transaksi terkait event.';
COMMENT ON COLUMN sales_tx.terminal_id IS 'Referensi terminal kasir.';
COMMENT ON COLUMN sales_tx.shift_id IS 'Referensi shift kasir.';
COMMENT ON COLUMN sales_tx.cashier_id IS 'Referensi kasir.';
COMMENT ON COLUMN sales_tx.salesperson_id IS 'Referensi salesperson/SPG.';
COMMENT ON COLUMN sales_tx.customer_id IS 'Referensi pelanggan.';
COMMENT ON COLUMN sales_tx.txstatus_id IS 'Referensi status transaksi (PAID, VOID, RETURN).';
COMMENT ON COLUMN sales_tx.ref_tx_id IS 'Referensi tx_id asal untuk transaksi retur/void.';
COMMENT ON COLUMN sales_tx.tx_date IS 'Tanggal dan waktu transaksi.';
COMMENT ON COLUMN sales_tx.gross_amount IS 'Total nilai kotor sebelum diskon.';
COMMENT ON COLUMN sales_tx.discount_amount IS 'Total nilai diskon transaksi.';
COMMENT ON COLUMN sales_tx.tax_amount IS 'Total nilai pajak.';
COMMENT ON COLUMN sales_tx.net_amount IS 'Total nilai bersih yang harus dibayar.';
COMMENT ON COLUMN sales_tx.void_reason IS 'Alasan pembatalan (void) atau retur transaksi.';
COMMENT ON COLUMN sales_tx.approved_by IS 'Referensi user supervisor/otorisator untuk void/retur.';
COMMENT ON COLUMN sales_tx.pos_version IS 'Versi aplikasi pos-desktop saat transaksi dibuat.';

-- sales_tx_item
COMMENT ON TABLE sales_tx_item IS 'Detail item baris transaksi penjualan (snapshot harga, promo, dan partner; immutable).';
COMMENT ON COLUMN sales_tx_item.tx_item_id IS 'Primary key ID detail item transaksi (TSID).';
COMMENT ON COLUMN sales_tx_item.tx_id IS 'Referensi header transaksi sales_tx.';
COMMENT ON COLUMN sales_tx_item.sku_id IS 'Referensi SKU.';
COMMENT ON COLUMN sales_tx_item.sku_code IS 'Snapshot kode SKU saat transaksi.';
COMMENT ON COLUMN sales_tx_item.sku_name IS 'Snapshot nama SKU saat transaksi.';
COMMENT ON COLUMN sales_tx_item.partner_id IS 'Snapshot partner pemilik SKU konsinyasi saat transaksi.';
COMMENT ON COLUMN sales_tx_item.qty IS 'Kuantitas item (negatif untuk retur).';
COMMENT ON COLUMN sales_tx_item.orisellprice IS 'Harga jual asli sebelum override manual.';
COMMENT ON COLUMN sales_tx_item.oridisctype IS 'Tipe diskon asli sebelum override manual.';
COMMENT ON COLUMN sales_tx_item.oridiscvalue IS 'Nilai diskon asli sebelum override manual.';
COMMENT ON COLUMN sales_tx_item.sellprice IS 'Harga jual final per unit yang diterapkan.';
COMMENT ON COLUMN sales_tx_item.disctype IS 'Tipe diskon final item.';
COMMENT ON COLUMN sales_tx_item.discvalue IS 'Nilai diskon final item.';
COMMENT ON COLUMN sales_tx_item.promo_id IS 'Referensi promoitem yang diterapkan pada item.';
COMMENT ON COLUMN sales_tx_item.promo_discount IS 'Nominal potongan dari promoitem.';
COMMENT ON COLUMN sales_tx_item.is_taxable IS 'Snapshot status kena pajak item.';
COMMENT ON COLUMN sales_tx_item.tax_amount IS 'Nominal pajak item.';
COMMENT ON COLUMN sales_tx_item.subtotal IS 'Subtotal akhir baris item.';

-- sales_tx_payment
COMMENT ON TABLE sales_tx_payment IS 'Detail pembayaran per transaksi (mendukung multi-metode/split payment; immutable).';
COMMENT ON COLUMN sales_tx_payment.tx_payment_id IS 'Primary key ID pembayaran transaksi (TSID).';
COMMENT ON COLUMN sales_tx_payment.tx_id IS 'Referensi header transaksi sales_tx.';
COMMENT ON COLUMN sales_tx_payment.paymentmethod_id IS 'Referensi metode pembayaran.';
COMMENT ON COLUMN sales_tx_payment.device_id IS 'Referensi perangkat EDC/QRIS jika pembayaran non-tunai.';
COMMENT ON COLUMN sales_tx_payment.amount IS 'Nominal pembayaran pada metode ini.';
COMMENT ON COLUMN sales_tx_payment.reference_no IS 'Nomor referensi/approval EDC atau QRIS.';
COMMENT ON COLUMN sales_tx_payment.paid_at IS 'Waktu pembayaran dicatat.';

-- audit_log
COMMENT ON TABLE audit_log IS 'Catatan jejak audit operasi sensitif (void, retur, tutup shift, perubahan harga, dll.).';
COMMENT ON COLUMN audit_log.audit_id IS 'Primary key ID log audit.';
COMMENT ON COLUMN audit_log.site_id IS 'Referensi site terjadinya aksi.';
COMMENT ON COLUMN audit_log.terminal_id IS 'Referensi terminal terjadinya aksi.';
COMMENT ON COLUMN audit_log.user_id IS 'Referensi user pelaku atau otorisator aksi.';
COMMENT ON COLUMN audit_log.action IS 'Jenis aksi audit (mis. VOID_TX, RETURN_TX, CLOSE_SHIFT).';
COMMENT ON COLUMN audit_log.entity_name IS 'Nama tabel/entitas target aksi.';
COMMENT ON COLUMN audit_log.entity_id IS 'ID entitas target aksi.';
COMMENT ON COLUMN audit_log.reason IS 'Alasan atau keterangan tambahan aksi.';
COMMENT ON COLUMN audit_log.created_at IS 'Waktu pencatatan log audit.';
