-- V1__init_schema.sql — Initial PostgreSQL 18 schema (managed by posadmin Flyway)

-- 1. Master & Reference Tables
CREATE TABLE site (
    site_id     INTEGER PRIMARY KEY,
    site_code   VARCHAR(20) NOT NULL UNIQUE,
    site_name   VARCHAR(100) NOT NULL,
    is_active   BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE role (
    role_id   SMALLINT PRIMARY KEY,
    role_code VARCHAR(20) NOT NULL UNIQUE,
    role_name VARCHAR(50) NOT NULL
);

CREATE TABLE "user" (
    user_id       BIGINT PRIMARY KEY,
    username      VARCHAR(50) NOT NULL UNIQUE,
    full_name     VARCHAR(100) NOT NULL,
    role_id       SMALLINT NOT NULL REFERENCES role(role_id),
    password_hash VARCHAR(255),
    pin_hash      VARCHAR(255),
    sync_version  BIGINT NOT NULL DEFAULT 1,
    is_active     BOOLEAN NOT NULL DEFAULT TRUE
);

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

CREATE TABLE paymentmethod (
    paymentmethod_id   SMALLINT PRIMARY KEY,
    paymentmethod_code VARCHAR(20) NOT NULL UNIQUE,
    paymentmethod_name VARCHAR(100) NOT NULL,
    is_active          BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE device (
    device_id        INTEGER PRIMARY KEY,
    device_code      VARCHAR(30) NOT NULL UNIQUE,
    device_name      VARCHAR(100) NOT NULL,
    site_id          INTEGER NOT NULL REFERENCES site(site_id),
    paymentmethod_id SMALLINT NOT NULL REFERENCES paymentmethod(paymentmethod_id),
    is_active        BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE customer (
    customer_id   BIGINT PRIMARY KEY,
    customer_code VARCHAR(30) NOT NULL UNIQUE,
    customer_name VARCHAR(100) NOT NULL,
    phone         VARCHAR(30),
    email         VARCHAR(100),
    is_active     BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE salesperson (
    salesperson_id   BIGINT PRIMARY KEY,
    salesperson_code VARCHAR(30) NOT NULL UNIQUE,
    salesperson_name VARCHAR(100) NOT NULL,
    site_id          INTEGER NOT NULL REFERENCES site(site_id),
    is_active        BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE siteevent (
    siteevent_id BIGINT PRIMARY KEY,
    site_id      INTEGER NOT NULL REFERENCES site(site_id),
    event_code   VARCHAR(30) NOT NULL UNIQUE,
    event_name   VARCHAR(100) NOT NULL,
    start_at     TIMESTAMP NOT NULL,
    end_at       TIMESTAMP NOT NULL,
    is_active    BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE promo (
    promo_id     BIGINT PRIMARY KEY,
    promo_code   VARCHAR(30) NOT NULL UNIQUE,
    promo_name   VARCHAR(100) NOT NULL,
    promo_type   VARCHAR(30) NOT NULL,
    start_at     TIMESTAMP NOT NULL,
    end_at       TIMESTAMP NOT NULL,
    sync_version BIGINT NOT NULL DEFAULT 1,
    is_active    BOOLEAN NOT NULL DEFAULT TRUE
);

-- 2. Master SKU & Branch Pricing
CREATE SEQUENCE sku_sync_version_seq START 1;

CREATE TABLE sku (
    sku_id            BIGINT PRIMARY KEY,
    sku_isdisabled    BOOLEAN NOT NULL DEFAULT FALSE,
    sku_code          VARCHAR(100),
    sku_name          VARCHAR(255),
    product_code      VARCHAR(100) NOT NULL DEFAULT '',
    variance_code     VARCHAR(100) NOT NULL DEFAULT '',
    skuopt_code       VARCHAR(100) NOT NULL DEFAULT '',
    brand_id          INTEGER,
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
    CONSTRAINT chk_sku_disc_rate CHECK (disctype <> 'RATE' OR discvalue <= 100)
);

CREATE INDEX idx_sku_sync_version ON sku(sync_version);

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

-- 3. Shift & Immutable Transactions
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
    qty            DECIMAL(12, 3) NOT NULL,
    orisellprice   DECIMAL(15, 2) NOT NULL,
    oridisctype    VARCHAR(10) NOT NULL DEFAULT 'NONE',
    oridiscvalue   DECIMAL(15, 2) NOT NULL DEFAULT 0,
    sellprice      DECIMAL(15, 2) NOT NULL,
    disctype       VARCHAR(10) NOT NULL DEFAULT 'NONE',
    discvalue      DECIMAL(15, 2) NOT NULL DEFAULT 0,
    promo_id       BIGINT REFERENCES promo(promo_id),
    promo_discount DECIMAL(15, 2) NOT NULL DEFAULT 0,
    is_taxable     BOOLEAN NOT NULL,
    tax_amount     DECIMAL(15, 2) NOT NULL DEFAULT 0,
    subtotal       DECIMAL(15, 2) NOT NULL
);

CREATE TABLE sales_tx_payment (
    tx_payment_id    BIGINT PRIMARY KEY,
    tx_id            BIGINT NOT NULL REFERENCES sales_tx(tx_id),
    paymentmethod_id SMALLINT NOT NULL REFERENCES paymentmethod(paymentmethod_id),
    device_id        INTEGER REFERENCES device(device_id),
    amount           DECIMAL(15, 2) NOT NULL,
    reference_no     VARCHAR(100),
    paid_at          TIMESTAMP NOT NULL
);

-- 4. Audit Trail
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

-- 5. Immutability Triggers for Transaction Tables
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
