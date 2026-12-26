-- init_local.sql — Initial Firebird 5 local schema (pos-desktop)

-- 1. Reference Tables
CREATE TABLE unit (
    unit_id      INTEGER NOT NULL PRIMARY KEY,
    unit_code    VARCHAR(30) NOT NULL UNIQUE,
    unit_name    VARCHAR(90) NOT NULL,
    description  VARCHAR(255),
    is_active    BOOLEAN DEFAULT TRUE NOT NULL,
    updated_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    sync_version BIGINT DEFAULT 1 NOT NULL
);

CREATE TABLE partner (
    partner_id   INTEGER NOT NULL PRIMARY KEY,
    partner_name VARCHAR(255) NOT NULL UNIQUE,
    is_active    BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE brand (
    brand_id       INTEGER NOT NULL PRIMARY KEY,
    brand_code     VARCHAR(30) NOT NULL UNIQUE,
    brand_name     VARCHAR(100) NOT NULL,
    unit_id        INTEGER NOT NULL REFERENCES unit(unit_id),
    is_consignment BOOLEAN DEFAULT FALSE NOT NULL,
    partner_id     INTEGER REFERENCES partner(partner_id),
    is_active      BOOLEAN DEFAULT TRUE NOT NULL,
    CONSTRAINT chk_brand_consignment_partner CHECK (
        (is_consignment = TRUE AND partner_id IS NOT NULL)
        OR (is_consignment = FALSE AND partner_id IS NULL)
    )
);

CREATE TABLE sitetype (
    sitetype_id   SMALLINT NOT NULL PRIMARY KEY,
    sitetype_name VARCHAR(30) NOT NULL UNIQUE
);

CREATE TABLE sitegrade (
    sitegrade_id   SMALLINT NOT NULL PRIMARY KEY,
    sitegrade_name VARCHAR(30) NOT NULL UNIQUE
);

CREATE TABLE site (
    site_id      INTEGER NOT NULL PRIMARY KEY,
    site_code    VARCHAR(20) NOT NULL UNIQUE,
    site_name    VARCHAR(100) NOT NULL,
    site_title   VARCHAR(150),
    site_address VARCHAR(500),
    site_phone   VARCHAR(30),
    site_email   VARCHAR(100),
    sitetype_id  SMALLINT DEFAULT 1 NOT NULL REFERENCES sitetype(sitetype_id),
    sitegrade_id SMALLINT DEFAULT 1 NOT NULL REFERENCES sitegrade(sitegrade_id),
    updated_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    sync_version BIGINT DEFAULT 1 NOT NULL,
    is_active    BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE site_unit (
    site_id INTEGER NOT NULL REFERENCES site(site_id),
    unit_id INTEGER NOT NULL REFERENCES unit(unit_id),
    PRIMARY KEY (site_id, unit_id)
);

CREATE TABLE site_brand (
    site_id  INTEGER NOT NULL REFERENCES site(site_id),
    brand_id INTEGER NOT NULL REFERENCES brand(brand_id),
    PRIMARY KEY (site_id, brand_id)
);

CREATE TABLE role (
    role_id   SMALLINT NOT NULL PRIMARY KEY,
    role_code VARCHAR(20) NOT NULL UNIQUE,
    role_name VARCHAR(50) NOT NULL
);

CREATE TABLE "user" (
    user_id       BIGINT NOT NULL PRIMARY KEY,
    username      VARCHAR(50) NOT NULL UNIQUE,
    full_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(100),
    role_id       SMALLINT NOT NULL REFERENCES role(role_id),
    partner_id    INTEGER,
    pin_hash      VARCHAR(255),
    last_login_at TIMESTAMP,
    sync_version  BIGINT DEFAULT 1 NOT NULL,
    is_active     BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE user_unit (
    user_id BIGINT NOT NULL REFERENCES "user"(user_id),
    unit_id INTEGER NOT NULL REFERENCES unit(unit_id),
    PRIMARY KEY (user_id, unit_id)
);

CREATE TABLE user_site (
    user_id BIGINT NOT NULL REFERENCES "user"(user_id),
    site_id INTEGER NOT NULL REFERENCES site(site_id),
    PRIMARY KEY (user_id, site_id)
);

CREATE TABLE channel (
    channel_id   SMALLINT NOT NULL PRIMARY KEY,
    channel_code VARCHAR(20) NOT NULL UNIQUE,
    channel_name VARCHAR(100) NOT NULL
);

CREATE TABLE txstatus (
    txstatus_id   SMALLINT NOT NULL PRIMARY KEY,
    txstatus_code VARCHAR(20) NOT NULL UNIQUE,
    txstatus_name VARCHAR(100) NOT NULL
);

CREATE TABLE terminal (
    terminal_id   SMALLINT NOT NULL PRIMARY KEY,
    terminal_code VARCHAR(20) NOT NULL UNIQUE,
    site_id       INTEGER NOT NULL,
    terminal_name VARCHAR(100) NOT NULL,
    is_active     BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE paymentmethod (
    paymentmethod_id   SMALLINT NOT NULL PRIMARY KEY,
    paymentmethod_code VARCHAR(20) NOT NULL UNIQUE,
    paymentmethod_name VARCHAR(100) NOT NULL,
    is_active          BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE device (
    device_id        INTEGER NOT NULL PRIMARY KEY,
    device_code      VARCHAR(30) NOT NULL UNIQUE,
    device_name      VARCHAR(100) NOT NULL,
    site_id          INTEGER NOT NULL,
    paymentmethod_id SMALLINT NOT NULL,
    is_active        BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE binset (
    binset_id   SMALLINT NOT NULL PRIMARY KEY,
    binset_name VARCHAR(60) NOT NULL UNIQUE,
    is_active   BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE bin (
    binset_id  SMALLINT NOT NULL REFERENCES binset(binset_id) ON DELETE CASCADE,
    bin_number VARCHAR(8) NOT NULL,
    PRIMARY KEY (binset_id, bin_number),
    CONSTRAINT chk_bin_number_digits CHECK (bin_number SIMILAR TO '[0-9]{4,8}')
);

CREATE INDEX idx_bin_number ON bin(bin_number);

CREATE TABLE customer (
    customer_id   BIGINT NOT NULL PRIMARY KEY,
    customer_code VARCHAR(30) NOT NULL UNIQUE,
    customer_name VARCHAR(100) NOT NULL,
    gender        VARCHAR(1),
    phone         VARCHAR(30),
    email         VARCHAR(100),
    is_active     BOOLEAN DEFAULT TRUE NOT NULL,
    CONSTRAINT chk_customer_gender CHECK (gender IS NULL OR gender IN ('M', 'F'))
);

CREATE TABLE salesperson (
    salesperson_id   BIGINT NOT NULL PRIMARY KEY,
    salesperson_code VARCHAR(30) NOT NULL UNIQUE,
    salesperson_name VARCHAR(100) NOT NULL,
    site_id          INTEGER NOT NULL,
    partner_id       INTEGER,
    updated_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    sync_version     BIGINT DEFAULT 1 NOT NULL,
    is_active        BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE siteevent (
    siteevent_id BIGINT NOT NULL PRIMARY KEY,
    site_id      INTEGER NOT NULL,
    event_code   VARCHAR(30) NOT NULL UNIQUE,
    event_name   VARCHAR(100) NOT NULL,
    start_at     TIMESTAMP NOT NULL,
    end_at       TIMESTAMP NOT NULL,
    is_active    BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE promoitem (
    promoitem_id        BIGINT NOT NULL PRIMARY KEY,
    promoitem_code      VARCHAR(30) NOT NULL UNIQUE,
    promoitem_name      VARCHAR(100) NOT NULL,
    promoitem_type      VARCHAR(30) NOT NULL,
    unit_id             INTEGER REFERENCES unit(unit_id),
    partner_id          INTEGER REFERENCES partner(partner_id),
    start_at            TIMESTAMP NOT NULL,
    end_at              TIMESTAMP NOT NULL,
    priority            INTEGER DEFAULT 100 NOT NULL,
    is_combinable       BOOLEAN DEFAULT FALSE NOT NULL,
    min_tx_amount       DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    item_match_mode     VARCHAR(20) DEFAULT 'MIX_MATCH' NOT NULL,
    trigger_qty         DECIMAL(12, 3) DEFAULT 1 NOT NULL,
    reward_qty          DECIMAL(12, 3) DEFAULT 0 NOT NULL,
    discount_type       VARCHAR(15) DEFAULT 'NONE' NOT NULL,
    discount_value      DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    bundle_price        DECIMAL(15, 2),
    max_discount_amount DECIMAL(15, 2),
    valid_days          VARCHAR(20),
    valid_time_from     TIME,
    valid_time_to       TIME,
    sync_version        BIGINT DEFAULT 1 NOT NULL,
    is_active           BOOLEAN DEFAULT TRUE NOT NULL
);

CREATE TABLE promoitem_brand (
    promoitem_id BIGINT NOT NULL REFERENCES promoitem(promoitem_id),
    brand_id     INTEGER NOT NULL REFERENCES brand(brand_id),
    PRIMARY KEY (promoitem_id, brand_id)
);

CREATE TABLE promoitem_site (
    promoitem_id BIGINT NOT NULL REFERENCES promoitem(promoitem_id),
    site_id      INTEGER NOT NULL REFERENCES site(site_id),
    PRIMARY KEY (promoitem_id, site_id)
);

CREATE TABLE promoitem_target (
    promoitem_target_id BIGINT NOT NULL PRIMARY KEY,
    promoitem_id        BIGINT NOT NULL REFERENCES promoitem(promoitem_id),
    target_type         VARCHAR(20) NOT NULL,
    target_code         VARCHAR(100) NOT NULL,
    min_qty             DECIMAL(12, 3) DEFAULT 1 NOT NULL,
    item_role           VARCHAR(15) DEFAULT 'TRIGGER' NOT NULL,
    CONSTRAINT chk_promoitem_target_type CHECK (target_type IN ('UNIT', 'BRAND', 'CATEGORY', 'SKU')),
    CONSTRAINT chk_promoitem_target_role CHECK (item_role IN ('TRIGGER', 'REWARD'))
);

CREATE TABLE promoitem_tier (
    promoitem_tier_id BIGINT NOT NULL PRIMARY KEY,
    promoitem_id      BIGINT NOT NULL REFERENCES promoitem(promoitem_id),
    min_qty           DECIMAL(12, 3) DEFAULT 1 NOT NULL,
    customer_tier     VARCHAR(30) DEFAULT 'ALL' NOT NULL,
    discount_type     VARCHAR(15) DEFAULT 'RATE' NOT NULL,
    discount_value    DECIMAL(15, 2) DEFAULT 0 NOT NULL
);

-- 2. Local Resolved SKU Table
CREATE TABLE sku (
    sku_id            BIGINT NOT NULL PRIMARY KEY,
    sku_isdisabled    BOOLEAN DEFAULT FALSE NOT NULL,
    sku_code          VARCHAR(100),
    sku_name          VARCHAR(255),
    product_code      VARCHAR(100) DEFAULT '' NOT NULL,
    variance_code     VARCHAR(100) DEFAULT '' NOT NULL,
    skuopt_code       VARCHAR(100) DEFAULT '' NOT NULL,
    brand_id          INTEGER,
    is_consignment    BOOLEAN DEFAULT FALSE NOT NULL,
    partner_id        INTEGER,
    origro            VARCHAR(100),
    orictg            VARCHAR(100),
    gro_id            INTEGER,
    ctg_id            INTEGER,
    sea_id            SMALLINT,
    sellprice         DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    disctype          VARCHAR(10) DEFAULT 'NONE' NOT NULL,
    discvalue         DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    is_taxable        BOOLEAN DEFAULT TRUE NOT NULL,
    source_updated_at TIMESTAMP,
    updated_at        TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    sync_version      BIGINT DEFAULT 1 NOT NULL,
    synced_at         TIMESTAMP,
    CONSTRAINT chk_sku_disctype CHECK (disctype IN ('NONE', 'VALUE', 'RATE')),
    CONSTRAINT chk_sku_discvalue CHECK (discvalue >= 0),
    CONSTRAINT chk_sku_disc_rate CHECK (disctype <> 'RATE' OR discvalue <= 100),
    CONSTRAINT chk_sku_consignment_partner CHECK (
        (is_consignment = TRUE AND partner_id IS NOT NULL)
        OR (is_consignment = FALSE AND partner_id IS NULL)
    )
);

CREATE INDEX idx_sku_sync_version ON sku(sync_version);

CREATE TABLE sku_barcode (
    barcode_id   BIGINT NOT NULL PRIMARY KEY,
    sku_id       BIGINT NOT NULL REFERENCES sku(sku_id),
    brand_id     INTEGER,
    barcode      VARCHAR(100) NOT NULL,
    is_primary   BOOLEAN DEFAULT FALSE NOT NULL,
    sync_version BIGINT DEFAULT 1 NOT NULL,
    is_active    BOOLEAN DEFAULT TRUE NOT NULL,
    CONSTRAINT uq_sku_barcode_brand UNIQUE (brand_id, barcode)
);

CREATE INDEX idx_sku_barcode_sku_id ON sku_barcode(sku_id);
CREATE INDEX idx_sku_code ON sku(sku_code);

-- 3. Shift & Immutable Transactions
CREATE TABLE shift (
    shift_id     BIGINT NOT NULL PRIMARY KEY,
    site_id      INTEGER NOT NULL,
    terminal_id  SMALLINT NOT NULL,
    cashier_id   BIGINT NOT NULL,
    opened_at    TIMESTAMP NOT NULL,
    closed_at    TIMESTAMP,
    opening_cash DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    closing_cash DECIMAL(15, 2),
    shift_status VARCHAR(20) NOT NULL
);

CREATE TABLE sales_tx (
    tx_id           BIGINT NOT NULL PRIMARY KEY,
    tx_number       VARCHAR(50) NOT NULL,
    site_id         INTEGER NOT NULL,
    channel_id      SMALLINT NOT NULL,
    siteevent_id    BIGINT,
    terminal_id     SMALLINT NOT NULL,
    shift_id        BIGINT NOT NULL,
    cashier_id      BIGINT NOT NULL,
    salesperson_id  BIGINT,
    customer_id     BIGINT,
    txstatus_id     SMALLINT NOT NULL,
    ref_tx_id       BIGINT,
    tx_date         TIMESTAMP NOT NULL,
    gross_amount    DECIMAL(15, 2) NOT NULL,
    discount_amount DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    tax_amount      DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    net_amount      DECIMAL(15, 2) NOT NULL,
    void_reason     VARCHAR(255),
    approved_by     BIGINT,
    pos_version     VARCHAR(16) NOT NULL
);

CREATE TABLE sales_tx_item (
    tx_item_id     BIGINT NOT NULL PRIMARY KEY,
    tx_id          BIGINT NOT NULL REFERENCES sales_tx(tx_id),
    sku_id         BIGINT NOT NULL,
    sku_code       VARCHAR(100) NOT NULL,
    sku_name       VARCHAR(255) NOT NULL,
    partner_id     INTEGER,
    qty            DECIMAL(12, 3) NOT NULL,
    orisellprice   DECIMAL(15, 2) NOT NULL,
    oridisctype    VARCHAR(10) DEFAULT 'NONE' NOT NULL,
    oridiscvalue   DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    sellprice      DECIMAL(15, 2) NOT NULL,
    disctype       VARCHAR(10) DEFAULT 'NONE' NOT NULL,
    discvalue      DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    promo_id       BIGINT,
    promo_discount DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    is_taxable     BOOLEAN NOT NULL,
    tax_amount     DECIMAL(15, 2) DEFAULT 0 NOT NULL,
    subtotal       DECIMAL(15, 2) NOT NULL
);

CREATE TABLE sales_tx_payment (
    tx_payment_id    BIGINT NOT NULL PRIMARY KEY,
    tx_id            BIGINT NOT NULL REFERENCES sales_tx(tx_id),
    paymentmethod_id SMALLINT NOT NULL,
    device_id        INTEGER,
    amount           DECIMAL(15, 2) NOT NULL,
    reference_no     VARCHAR(100),
    paid_at          TIMESTAMP NOT NULL
);

-- 4. Local Draft (HOLD), Sync Outbox & Terminal Sequence
CREATE TABLE sales_tx_hold (
    hold_id      BIGINT NOT NULL PRIMARY KEY,
    terminal_id  SMALLINT NOT NULL,
    cashier_id   BIGINT NOT NULL,
    payload_json BLOB SUB_TYPE TEXT NOT NULL,
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE TABLE tx_sync_outbox (
    tx_id         BIGINT NOT NULL PRIMARY KEY REFERENCES sales_tx(tx_id),
    sync_status   VARCHAR(20) DEFAULT 'PENDING' NOT NULL,
    retry_count   SMALLINT DEFAULT 0 NOT NULL,
    next_retry_at TIMESTAMP,
    last_error    VARCHAR(255),
    synced_at     TIMESTAMP
);

CREATE TABLE terminal_sequence (
    seq_date     DATE NOT NULL PRIMARY KEY,
    last_seq     INTEGER DEFAULT 0 NOT NULL
);

-- 5. Immutability Triggers for Transaction Tables
CREATE EXCEPTION ex_invalid_user_partner 'Aturan role PARTNER dan partner_id pada user tidak terpenuhi';

SET TERM ^ ;

CREATE TRIGGER trg_user_partner_role_check FOR "user"
ACTIVE BEFORE INSERT OR UPDATE POSITION 0
AS
DECLARE VARIABLE v_role_code VARCHAR(20);
BEGIN
    SELECT UPPER(role_code) FROM role WHERE role_id = NEW.role_id INTO :v_role_code;
    IF (v_role_code IS NOT NULL) THEN
    BEGIN
        IF ((v_role_code = 'PARTNER' AND NEW.partner_id IS NULL)
            OR (v_role_code <> 'PARTNER' AND NEW.partner_id IS NOT NULL)) THEN
            EXCEPTION ex_invalid_user_partner;
    END
END^

CREATE TRIGGER trg_sales_tx_immutable FOR sales_tx
ACTIVE BEFORE UPDATE OR DELETE POSITION 0
AS
BEGIN
    EXCEPTION;
END^

CREATE TRIGGER trg_sales_tx_item_immutable FOR sales_tx_item
ACTIVE BEFORE UPDATE OR DELETE POSITION 0
AS
BEGIN
    EXCEPTION;
END^

CREATE TRIGGER trg_sales_tx_payment_immutable FOR sales_tx_payment
ACTIVE BEFORE UPDATE OR DELETE POSITION 0
AS
BEGIN
    EXCEPTION;
END^

SET TERM ; ^
