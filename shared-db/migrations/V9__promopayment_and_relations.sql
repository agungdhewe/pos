-- ============================================================================
-- V8: Promo Payment, PaymentMethod-Binset, Device Decoupling, Sales Snapshot & MARKETING Role
-- ============================================================================

-- 1. Tambah Role 8 = MARKETING
INSERT INTO role (role_id, role_code, role_name, allow_web_login, allow_view_item_cost)
VALUES (8, 'MARKETING', 'Marketing', TRUE, FALSE)
ON CONFLICT (role_id) DO UPDATE
SET role_code = EXCLUDED.role_code,
    role_name = EXCLUDED.role_name,
    allow_web_login = EXCLUDED.allow_web_login,
    allow_view_item_cost = EXCLUDED.allow_view_item_cost;

-- 2. Tambah kolom baru pada paymentmethod & relasi paymentmethod_binset
ALTER TABLE paymentmethod
    ADD COLUMN IF NOT EXISTS is_cash BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS allow_split_default BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS requires_bin BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE paymentmethod
SET is_cash = TRUE
WHERE paymentmethod_id = 1 OR UPPER(paymentmethod_code) = 'CASH';

COMMENT ON COLUMN paymentmethod.is_cash IS 'Penanda resmi metode pembayaran Tunai (menggantikan hardcode CASH/id=1).';
COMMENT ON COLUMN paymentmethod.allow_split_default IS 'Izin default split payment saat tidak ada promopayment aktif.';
COMMENT ON COLUMN paymentmethod.requires_bin IS 'Penanda bagi kasir untuk meminta input 4-8 digit BIN kartu.';

CREATE TABLE IF NOT EXISTS paymentmethod_binset (
    paymentmethod_id SMALLINT NOT NULL REFERENCES paymentmethod(paymentmethod_id) ON DELETE CASCADE,
    binset_id        SMALLINT NOT NULL REFERENCES binset(binset_id) ON DELETE RESTRICT,
    PRIMARY KEY (paymentmethod_id, binset_id)
);

COMMENT ON TABLE paymentmethod_binset IS 'Relasi many-to-many antara metode pembayaran dan kelompok BIN kartu.';
COMMENT ON COLUMN paymentmethod_binset.paymentmethod_id IS 'Referensi ke paymentmethod.';
COMMENT ON COLUMN paymentmethod_binset.binset_id IS 'Referensi ke binset.';

-- 3. Lepas relasi device -> paymentmethod (device independen dari paymentmethod)
ALTER TABLE device
    DROP COLUMN IF EXISTS paymentmethod_id;

-- 4. Tabel utama promopayment & tabel anak
CREATE SEQUENCE IF NOT EXISTS promopayment_id_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS promopayment_brand_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE promopayment (
    promopayment_id       BIGINT PRIMARY KEY DEFAULT nextval('promopayment_id_seq'),
    promopayment_code     VARCHAR(30) NOT NULL UNIQUE,
    promopayment_name     VARCHAR(100) NOT NULL,
    paymentmethod_id      SMALLINT NOT NULL REFERENCES paymentmethod(paymentmethod_id) ON DELETE RESTRICT,
    is_always             BOOLEAN NOT NULL DEFAULT FALSE,
    start_date            DATE,
    end_date              DATE,
    valid_days            VARCHAR(20),
    valid_time_from       TIME,
    valid_time_to         TIME,
    allow_split_payment   BOOLEAN NOT NULL DEFAULT FALSE,
    discount_type         VARCHAR(15) NOT NULL DEFAULT 'RATE'
                          CHECK (discount_type IN ('RATE', 'VALUE')),
    discount_value        DECIMAL(15, 2) NOT NULL DEFAULT 0,
    max_discount_amount   DECIMAL(15, 2),
    min_payment_amount    DECIMAL(15, 2) NOT NULL DEFAULT 0,
    max_item_discount_pct DECIMAL(5, 2),
    cost_bearer           VARCHAR(20) NOT NULL DEFAULT 'COMPANY'
                          CHECK (cost_bearer IN ('COMPANY', 'PARTNER', 'BANK', 'SHARED')),
    company_share_pct     DECIMAL(5, 2) NOT NULL DEFAULT 100.00,
    partner_share_pct     DECIMAL(5, 2) NOT NULL DEFAULT 0.00,
    bank_share_pct        DECIMAL(5, 2) NOT NULL DEFAULT 0.00,
    funding_bank_note     VARCHAR(100),
    approval_status       VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
                          CHECK (approval_status IN ('DRAFT', 'REQUESTED', 'RETURNED', 'APPROVED', 'REJECTED')),
    created_by            BIGINT NOT NULL REFERENCES "user"(user_id),
    requested_by          BIGINT REFERENCES "user"(user_id),
    requested_at          TIMESTAMP,
    approved_by           BIGINT REFERENCES "user"(user_id),
    approved_at           TIMESTAMP,
    approval_note         VARCHAR(255),
    sync_version          BIGINT NOT NULL DEFAULT 1,
    is_active             BOOLEAN NOT NULL DEFAULT TRUE,
    created_at            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_promopayment_always_dates CHECK (
        (is_always = TRUE AND start_date IS NULL AND end_date IS NULL)
        OR (is_always = FALSE AND start_date IS NOT NULL AND end_date IS NOT NULL AND end_date >= start_date)
    ),
    CONSTRAINT chk_promopayment_time_window CHECK (
        (valid_time_from IS NULL AND valid_time_to IS NULL)
        OR (valid_time_from IS NOT NULL AND valid_time_to IS NOT NULL AND valid_time_to > valid_time_from)
    ),
    CONSTRAINT chk_promopayment_share_sum CHECK (
        company_share_pct >= 0 AND partner_share_pct >= 0 AND bank_share_pct >= 0
        AND (company_share_pct + partner_share_pct + bank_share_pct) = 100.00
    )
);

CREATE UNIQUE INDEX uq_promopayment_always_active
    ON promopayment (paymentmethod_id)
    WHERE is_always = TRUE AND is_active = TRUE AND approval_status <> 'REJECTED';

CREATE INDEX idx_promopayment_pm_status
    ON promopayment (paymentmethod_id, approval_status, is_active);

COMMENT ON TABLE promopayment IS 'Aturan diskon berbasis metode pembayaran yang dieksekusi setelah promoitem.';
COMMENT ON COLUMN promopayment.promopayment_id IS 'Primary key promo payment.';
COMMENT ON COLUMN promopayment.promopayment_code IS 'Kode unik promo payment.';
COMMENT ON COLUMN promopayment.promopayment_name IS 'Nama promo payment.';
COMMENT ON COLUMN promopayment.paymentmethod_id IS 'Metode pembayaran target (1 promo payment untuk 1 payment method).';
COMMENT ON COLUMN promopayment.is_always IS 'TRUE = berlaku terus sebagai fallback; FALSE = override periode tertentu.';
COMMENT ON COLUMN promopayment.start_date IS 'Tanggal mulai berlaku (wajib jika is_always=FALSE).';
COMMENT ON COLUMN promopayment.end_date IS 'Tanggal selesai berlaku (wajib >= start_date jika is_always=FALSE).';
COMMENT ON COLUMN promopayment.valid_days IS 'Daftar hari berlaku (opsional, NULL = semua hari).';
COMMENT ON COLUMN promopayment.valid_time_from IS 'Jam mulai berlaku (opsional, tidak lintas hari).';
COMMENT ON COLUMN promopayment.valid_time_to IS 'Jam selesai berlaku (wajib > valid_time_from).';
COMMENT ON COLUMN promopayment.allow_split_payment IS 'Menentukan apakah split payment diizinkan saat promo ini aktif.';
COMMENT ON COLUMN promopayment.discount_type IS 'Tipe potongan: RATE (%) atau VALUE (Rp).';
COMMENT ON COLUMN promopayment.discount_value IS 'Nilai diskon sesuai discount_type.';
COMMENT ON COLUMN promopayment.max_discount_amount IS 'Batas maksimal nominal potongan per transaksi.';
COMMENT ON COLUMN promopayment.min_payment_amount IS 'Minimal nominal pembayaran pada metode ini.';
COMMENT ON COLUMN promopayment.max_item_discount_pct IS 'Batas maksimal diskon promoitem efektif (0-100) agar item tetap eligible.';
COMMENT ON COLUMN promopayment.cost_bearer IS 'Penanggung biaya promo default: COMPANY, PARTNER, BANK, SHARED.';
COMMENT ON COLUMN promopayment.company_share_pct IS 'Persentase tanggungan Company.';
COMMENT ON COLUMN promopayment.partner_share_pct IS 'Persentase tanggungan Brand/Partner.';
COMMENT ON COLUMN promopayment.bank_share_pct IS 'Persentase tanggungan Bank.';
COMMENT ON COLUMN promopayment.funding_bank_note IS 'Catatan bank sponsor dan nomor perjanjian kerja sama.';
COMMENT ON COLUMN promopayment.approval_status IS 'Status workflow approval: DRAFT, REQUESTED, RETURNED, APPROVED, REJECTED.';
COMMENT ON COLUMN promopayment.created_by IS 'Pembuat promo payment.';
COMMENT ON COLUMN promopayment.requested_by IS 'User yang mengajukan approval.';
COMMENT ON COLUMN promopayment.requested_at IS 'Timestamp pengajuan approval.';
COMMENT ON COLUMN promopayment.approved_by IS 'User approver (MANAGER/ADMIN).';
COMMENT ON COLUMN promopayment.approved_at IS 'Timestamp keputusan approval.';
COMMENT ON COLUMN promopayment.approval_note IS 'Catatan alasan RETURN atau REJECT.';
COMMENT ON COLUMN promopayment.sync_version IS 'Versi sinkronisasi ke pos-api/pos-desktop.';
COMMENT ON COLUMN promopayment.is_active IS 'Status aktif promo payment.';

CREATE TABLE promopayment_exclude_bin (
    promopayment_id BIGINT NOT NULL REFERENCES promopayment(promopayment_id) ON DELETE CASCADE,
    bin_number      VARCHAR(8) NOT NULL,
    PRIMARY KEY (promopayment_id, bin_number),
    CONSTRAINT chk_promopayment_exclude_bin_digits CHECK (bin_number ~ '^[0-9]{4,8}$')
);

CREATE INDEX idx_promopayment_exclude_bin_num ON promopayment_exclude_bin (bin_number);

COMMENT ON TABLE promopayment_exclude_bin IS 'Daftar BIN kartu yang dikecualikan dari promo payment.';
COMMENT ON COLUMN promopayment_exclude_bin.promopayment_id IS 'Referensi ke promopayment.';
COMMENT ON COLUMN promopayment_exclude_bin.bin_number IS 'Nomor BIN (4-8 digit) yang dikecualikan.';

CREATE TABLE promopayment_brand (
    promopayment_brand_id BIGINT PRIMARY KEY DEFAULT nextval('promopayment_brand_id_seq'),
    promopayment_id       BIGINT NOT NULL REFERENCES promopayment(promopayment_id) ON DELETE CASCADE,
    brand_id              INTEGER NOT NULL REFERENCES brand(brand_id) ON DELETE RESTRICT,
    cost_bearer           VARCHAR(20) NOT NULL
                          CHECK (cost_bearer IN ('COMPANY', 'PARTNER', 'BANK', 'SHARED')),
    company_share_pct     DECIMAL(5, 2) NOT NULL DEFAULT 100.00,
    partner_share_pct     DECIMAL(5, 2) NOT NULL DEFAULT 0.00,
    bank_share_pct        DECIMAL(5, 2) NOT NULL DEFAULT 0.00,
    CONSTRAINT uq_promopayment_brand UNIQUE (promopayment_id, brand_id),
    CONSTRAINT chk_promopayment_brand_share_sum CHECK (
        company_share_pct >= 0 AND partner_share_pct >= 0 AND bank_share_pct >= 0
        AND (company_share_pct + partner_share_pct + bank_share_pct) = 100.00
    )
);

COMMENT ON TABLE promopayment_brand IS 'Pembatasan brand dan override sharing cost per brand pada promopayment.';
COMMENT ON COLUMN promopayment_brand.promopayment_brand_id IS 'Primary key promopayment_brand.';
COMMENT ON COLUMN promopayment_brand.promopayment_id IS 'Referensi ke promopayment.';
COMMENT ON COLUMN promopayment_brand.brand_id IS 'Referensi ke brand.';
COMMENT ON COLUMN promopayment_brand.cost_bearer IS 'Penanggung biaya khusus brand ini.';
COMMENT ON COLUMN promopayment_brand.company_share_pct IS 'Porsi Company (%) khusus brand ini.';
COMMENT ON COLUMN promopayment_brand.partner_share_pct IS 'Porsi Brand/Partner (%) khusus brand ini.';
COMMENT ON COLUMN promopayment_brand.bank_share_pct IS 'Porsi Bank (%) khusus brand ini.';

CREATE TABLE promopayment_site (
    promopayment_id BIGINT NOT NULL REFERENCES promopayment(promopayment_id) ON DELETE CASCADE,
    site_id         INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    PRIMARY KEY (promopayment_id, site_id)
);

COMMENT ON TABLE promopayment_site IS 'Cakupan site spesifik untuk promopayment (kosong berarti berlaku nasional).';
COMMENT ON COLUMN promopayment_site.promopayment_id IS 'Referensi ke promopayment.';
COMMENT ON COLUMN promopayment_site.site_id IS 'Referensi ke site.';

-- 5. Snapshot rekonsiliasi pada sales_tx_payment
ALTER TABLE sales_tx_payment
    ADD COLUMN IF NOT EXISTS bin_prefix VARCHAR(8),
    ADD COLUMN IF NOT EXISTS promopayment_id BIGINT REFERENCES promopayment(promopayment_id),
    ADD COLUMN IF NOT EXISTS payment_discount_amount DECIMAL(15, 2) NOT NULL DEFAULT 0;

COMMENT ON COLUMN sales_tx_payment.bin_prefix IS 'Prefix BIN kartu (4-8 digit) tanpa menyimpan nomor kartu penuh.';
COMMENT ON COLUMN sales_tx_payment.promopayment_id IS 'Referensi promopayment yang diterapkan pada pembayaran ini.';
COMMENT ON COLUMN sales_tx_payment.payment_discount_amount IS 'Nominal potongan promopayment pada baris pembayaran ini.';

-- 6. Menu Sidebar promopayment pada kelompok PROMO_PRICE & akses role ADMIN / MARKETING
INSERT INTO menu_item (menu_key, menu_label, icon_class, group_id, sort_order, is_admin_mandatory, is_active)
VALUES (
    'promopayment',
    'Promo Payment',
    'bi-credit-card-2-front',
    (SELECT group_id FROM menu_group WHERE group_code = 'PROMO_PRICE'),
    30,
    FALSE,
    TRUE
)
ON CONFLICT (menu_key) DO NOTHING;

INSERT INTO role_menu (role_id, menu_key)
SELECT r.role_id, 'promopayment'
FROM role r
WHERE UPPER(r.role_code) IN ('ADMIN', 'MARKETING')
ON CONFLICT DO NOTHING;

INSERT INTO role_menu (role_id, menu_key)
VALUES
    (8, 'dashboard'),
    (8, 'promopayment'),
    (8, 'promoitem'),
    (8, 'paymentmethod'),
    (8, 'binset'),
    (8, 'brand'),
    (8, 'site')
ON CONFLICT DO NOTHING;
