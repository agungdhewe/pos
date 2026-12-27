-- ============================================================================
-- V2: Enterprise Promo Workflow (Approval, Cost Sharing, Quota, Payment & Channel)
-- ============================================================================

-- 1. Perluasan kolom promoitem untuk Workflow Approval, Cost Sharing, Kelipatan, Kuota & Stacking
ALTER TABLE promoitem
    ADD COLUMN approval_status     VARCHAR(20)    NOT NULL DEFAULT 'DRAFT'
        CHECK (approval_status IN ('DRAFT', 'REQUESTED', 'RETURNED', 'APPROVED', 'REJECTED')),
    ADD COLUMN created_by          BIGINT         REFERENCES "user"(user_id),
    ADD COLUMN requested_by        BIGINT         REFERENCES "user"(user_id),
    ADD COLUMN requested_at        TIMESTAMP,
    ADD COLUMN approved_by         BIGINT         REFERENCES "user"(user_id),
    ADD COLUMN approved_at         TIMESTAMP,
    ADD COLUMN approval_note       VARCHAR(255),
    ADD COLUMN cost_bearer         VARCHAR(20)    NOT NULL DEFAULT 'COMPANY'
        CHECK (cost_bearer IN ('COMPANY', 'PARTNER', 'BANK', 'SHARED')),
    ADD COLUMN company_share_pct   DECIMAL(5, 2)  NOT NULL DEFAULT 100.00,
    ADD COLUMN partner_share_pct   DECIMAL(5, 2)  NOT NULL DEFAULT 0.00,
    ADD COLUMN bank_share_pct      DECIMAL(5, 2)  NOT NULL DEFAULT 0.00,
    ADD COLUMN funding_bank_note   VARCHAR(100),
    ADD COLUMN is_multiple         BOOLEAN        NOT NULL DEFAULT FALSE,
    ADD COLUMN max_multiple_per_tx SMALLINT,
    ADD COLUMN reward_apply_mode   VARCHAR(20)    NOT NULL DEFAULT 'CHEAPEST'
        CHECK (reward_apply_mode IN ('CHEAPEST', 'MOST_EXPENSIVE', 'FIXED_REWARD')),
    ADD COLUMN max_usage_total     INTEGER,
    ADD COLUMN max_usage_per_site  INTEGER,
    ADD COLUMN max_usage_per_member INTEGER,
    ADD COLUMN max_usage_per_tx    INTEGER,
    ADD COLUMN discount_value_2    DECIMAL(15, 2) NOT NULL DEFAULT 0,
    ADD COLUMN stack_mode          VARCHAR(20)    NOT NULL DEFAULT 'EXCLUSIVE'
        CHECK (stack_mode IN ('EXCLUSIVE', 'STACKABLE', 'PRIORITY_GROUP')),
    ADD COLUMN stack_group         VARCHAR(30),
    ADD COLUMN is_urgent           BOOLEAN        NOT NULL DEFAULT FALSE,
    ADD COLUMN urgent_reason       VARCHAR(255);

CREATE INDEX idx_promoitem_approval_status ON promoitem(approval_status);

COMMENT ON COLUMN promoitem.approval_status IS 'Status workflow approval promo (DRAFT, REQUESTED, RETURNED, APPROVED, REJECTED).';
COMMENT ON COLUMN promoitem.created_by IS 'User pembuat draft promo.';
COMMENT ON COLUMN promoitem.requested_by IS 'User yang mengajukan request approval promo.';
COMMENT ON COLUMN promoitem.requested_at IS 'Waktu pengajuan request approval promo.';
COMMENT ON COLUMN promoitem.approved_by IS 'User approver (MANAGER / MANAGER-UNIT / ADMIN) yang memproses approval.';
COMMENT ON COLUMN promoitem.approved_at IS 'Waktu persetujuan / pengembalian / penolakan promo.';
COMMENT ON COLUMN promoitem.approval_note IS 'Catatan dari approver (wajib saat RETURNED atau REJECTED).';
COMMENT ON COLUMN promoitem.cost_bearer IS 'Penanggung biaya diskon (COMPANY, PARTNER, BANK, SHARED).';
COMMENT ON COLUMN promoitem.company_share_pct IS 'Persentase beban biaya diskon oleh perusahaan (0-100).';
COMMENT ON COLUMN promoitem.partner_share_pct IS 'Persentase beban biaya diskon oleh partner konsinyasi (0-100).';
COMMENT ON COLUMN promoitem.bank_share_pct IS 'Persentase beban biaya diskon oleh bank sponsor (0-100).';
COMMENT ON COLUMN promoitem.funding_bank_note IS 'Catatan nama/kode bank sponsor dan nomor perjanjian kerja sama.';
COMMENT ON COLUMN promoitem.is_multiple IS 'Apakah promo berlaku kelipatan per transaksi.';
COMMENT ON COLUMN promoitem.max_multiple_per_tx IS 'Batas maksimal kelipatan dalam satu transaksi (NULL = tanpa batas).';
COMMENT ON COLUMN promoitem.reward_apply_mode IS 'Mode pemilihan item reward (CHEAPEST, MOST_EXPENSIVE, FIXED_REWARD).';
COMMENT ON COLUMN promoitem.max_usage_total IS 'Kuota maksimal penggunaan promo secara nasional.';
COMMENT ON COLUMN promoitem.max_usage_per_site IS 'Kuota maksimal penggunaan promo per site.';
COMMENT ON COLUMN promoitem.max_usage_per_member IS 'Kuota maksimal penggunaan promo per member/customer.';
COMMENT ON COLUMN promoitem.max_usage_per_tx IS 'Kuota maksimal penggunaan promo per transaksi.';
COMMENT ON COLUMN promoitem.discount_value_2 IS 'Diskon bertingkat kedua (%) khusus tipe RATE (cascading discount).';
COMMENT ON COLUMN promoitem.stack_mode IS 'Aturan penggabungan promo (EXCLUSIVE, STACKABLE, PRIORITY_GROUP).';
COMMENT ON COLUMN promoitem.stack_group IS 'Nama grup kompetisi stacking untuk mode PRIORITY_GROUP.';
COMMENT ON COLUMN promoitem.is_urgent IS 'Penanda promo darurat yang melewati validasi lead time H-n.';
COMMENT ON COLUMN promoitem.urgent_reason IS 'Alasan pengajuan promo darurat (wajib jika is_urgent = TRUE).';

-- 2. Perluasan constraint promoitem_target (GROUP, SEASON, PRODUCT & EXCLUDE)
ALTER TABLE promoitem_target
    DROP CONSTRAINT IF EXISTS promoitem_target_target_type_check,
    DROP CONSTRAINT IF EXISTS promoitem_target_item_role_check;

ALTER TABLE promoitem_target
    ADD CONSTRAINT promoitem_target_target_type_check
        CHECK (target_type IN ('UNIT', 'BRAND', 'CATEGORY', 'SKU', 'GROUP', 'SEASON', 'PRODUCT')),
    ADD CONSTRAINT promoitem_target_item_role_check
        CHECK (item_role IN ('TRIGGER', 'REWARD', 'EXCLUDE'));

COMMENT ON COLUMN promoitem_target.target_type IS 'Tipe target promo (UNIT, BRAND, CATEGORY, SKU, GROUP, SEASON, PRODUCT).';
COMMENT ON COLUMN promoitem_target.item_role IS 'Peran target item (TRIGGER, REWARD, EXCLUDE).';

-- 3. Perluasan promoitem_tier (min_amount)
ALTER TABLE promoitem_tier
    ADD COLUMN min_amount DECIMAL(15, 2) NOT NULL DEFAULT 0;

COMMENT ON COLUMN promoitem_tier.min_amount IS 'Minimum nominal belanja untuk memicu tier promo.';

-- 4. Tabel cakupan pembayaran & BIN (promoitem_payment)
CREATE TABLE promoitem_payment (
    promoitem_payment_id BIGINT  PRIMARY KEY,
    promoitem_id         BIGINT  NOT NULL REFERENCES promoitem(promoitem_id) ON DELETE CASCADE,
    paymentmethod_id     INTEGER NOT NULL REFERENCES paymentmethod(paymentmethod_id),
    binset_id            INTEGER REFERENCES binset(binset_id)
);

CREATE INDEX idx_promoitem_payment_promo ON promoitem_payment(promoitem_id);

COMMENT ON TABLE promoitem_payment IS 'Cakupan metode pembayaran dan BIN set kartu yang berlaku untuk promo.';
COMMENT ON COLUMN promoitem_payment.promoitem_payment_id IS 'Primary key aturan pembayaran promo.';
COMMENT ON COLUMN promoitem_payment.promoitem_id IS 'Referensi ke tabel promoitem.';
COMMENT ON COLUMN promoitem_payment.paymentmethod_id IS 'Referensi ke metode pembayaran (paymentmethod).';
COMMENT ON COLUMN promoitem_payment.binset_id IS 'Referensi opsional ke grup BIN kartu (binset).';

-- 5. Tabel cakupan channel penjualan (promoitem_channel)
CREATE TABLE promoitem_channel (
    promoitem_channel_id BIGINT  PRIMARY KEY,
    promoitem_id         BIGINT  NOT NULL REFERENCES promoitem(promoitem_id) ON DELETE CASCADE,
    channel_id           INTEGER NOT NULL REFERENCES channel(channel_id)
);

CREATE UNIQUE INDEX uq_promoitem_channel ON promoitem_channel(promoitem_id, channel_id);

COMMENT ON TABLE promoitem_channel IS 'Cakupan channel penjualan yang berlaku untuk promo.';
COMMENT ON COLUMN promoitem_channel.promoitem_channel_id IS 'Primary key aturan channel promo.';
COMMENT ON COLUMN promoitem_channel.promoitem_id IS 'Referensi ke tabel promoitem.';
COMMENT ON COLUMN promoitem_channel.channel_id IS 'Referensi ke master channel.';

-- 6. Izinkan audit_log back-office tanpa site_id / terminal_id
ALTER TABLE audit_log
    ALTER COLUMN site_id DROP NOT NULL,
    ALTER COLUMN terminal_id DROP NOT NULL;
