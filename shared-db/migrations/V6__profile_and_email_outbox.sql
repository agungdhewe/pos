-- ============================================================================
-- V6: My Profile (password_changed_at) & Transactional Email Outbox Queue
-- ============================================================================

-- 1. Penambahan kolom password_changed_at pada tabel "user"
ALTER TABLE "user"
    ADD COLUMN IF NOT EXISTS password_changed_at TIMESTAMP;

COMMENT ON COLUMN "user".password_changed_at IS 'Timestamp terakhir password pengguna di-set, diubah, atau direset.';

-- 2. Sequence & Tabel email_outbox (Transactional Outbox Pattern untuk horizontal scaling)
CREATE SEQUENCE IF NOT EXISTS email_outbox_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE email_outbox (
    outbox_id       BIGINT PRIMARY KEY DEFAULT nextval('email_outbox_id_seq'),
    recipient_email VARCHAR(100) NOT NULL,
    template_type   VARCHAR(40) NOT NULL
                    CHECK (template_type IN ('PASSWORD_CHANGED_NOTIFY', 'USER_INVITATION', 'PASSWORD_RESET_LINK')),
    subject         VARCHAR(200) NOT NULL,
    payload_json    TEXT NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
    attempt_count   SMALLINT NOT NULL DEFAULT 0,
    max_attempts    SMALLINT NOT NULL DEFAULT 5,
    next_attempt_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error      VARCHAR(500),
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at         TIMESTAMP
);

CREATE INDEX idx_email_outbox_status_next_attempt
    ON email_outbox (status, next_attempt_at);

COMMENT ON TABLE email_outbox IS 'Antrean email latar belakang berbasis database (transactional outbox) agar aman multi-instance.';
COMMENT ON COLUMN email_outbox.outbox_id IS 'Primary key antrean email.';
COMMENT ON COLUMN email_outbox.recipient_email IS 'Alamat email penerima notifikasi.';
COMMENT ON COLUMN email_outbox.template_type IS 'Jenis template email: PASSWORD_CHANGED_NOTIFY, USER_INVITATION, PASSWORD_RESET_LINK.';
COMMENT ON COLUMN email_outbox.subject IS 'Judul email yang akan dikirim.';
COMMENT ON COLUMN email_outbox.payload_json IS 'Parameter dinamis JSON untuk merender isi email (tanpa menyimpan password plaintext).';
COMMENT ON COLUMN email_outbox.status IS 'Status antrean: PENDING, PROCESSING, SENT, FAILED.';
COMMENT ON COLUMN email_outbox.attempt_count IS 'Jumlah percobaan pengiriman yang sudah dilakukan.';
COMMENT ON COLUMN email_outbox.max_attempts IS 'Batas maksimal percobaan pengiriman ulang.';
COMMENT ON COLUMN email_outbox.next_attempt_at IS 'Jadwal percobaan pengiriman berikutnya (exponential backoff).';
COMMENT ON COLUMN email_outbox.last_error IS 'Ringkasan error pengiriman terakhir apabila gagal.';
COMMENT ON COLUMN email_outbox.created_at IS 'Timestamp saat antrean email dibuat.';
COMMENT ON COLUMN email_outbox.sent_at IS 'Timestamp saat email berhasil dikirim melalui SMTP.';
