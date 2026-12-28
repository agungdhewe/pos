-- ============================================================================
-- V5: User Onboarding, Self-Activation, Password Reset & Nullable Web Audit Log
-- ============================================================================

-- 1. Sequence & Tabel user_invitation
CREATE SEQUENCE IF NOT EXISTS user_invitation_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE user_invitation (
    invitation_id    BIGINT PRIMARY KEY DEFAULT nextval('user_invitation_id_seq'),
    email            VARCHAR(100) NOT NULL,
    role_id          SMALLINT NOT NULL REFERENCES role(role_id),
    partner_id       INTEGER REFERENCES partner(partner_id) ON DELETE RESTRICT,
    token_hash       CHAR(64) NOT NULL UNIQUE,
    status           VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                     CHECK (status IN ('PENDING', 'ACCEPTED', 'EXPIRED', 'REVOKED')),
    expires_at       TIMESTAMP NOT NULL,
    invited_by       BIGINT NOT NULL REFERENCES "user"(user_id),
    accepted_user_id BIGINT REFERENCES "user"(user_id),
    accepted_at      TIMESTAMP,
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uq_user_invitation_pending_email
    ON user_invitation (LOWER(email))
    WHERE status = 'PENDING';

CREATE INDEX idx_user_invitation_status_expires
    ON user_invitation (status, expires_at);

COMMENT ON TABLE user_invitation IS 'Undangan calon pengguna baru yang diterbitkan oleh admin untuk proses self-onboarding.';
COMMENT ON COLUMN user_invitation.invitation_id IS 'Primary key undangan pengguna.';
COMMENT ON COLUMN user_invitation.email IS 'Alamat email calon pengguna yang diundang.';
COMMENT ON COLUMN user_invitation.role_id IS 'Referensi role yang akan diberikan saat aktivasi akun.';
COMMENT ON COLUMN user_invitation.partner_id IS 'Referensi partner (wajib untuk role PARTNER, NULL untuk role lain).';
COMMENT ON COLUMN user_invitation.token_hash IS 'Hash SHA-256 (64 hex) dari token undangan acak; token mentah tidak disimpan.';
COMMENT ON COLUMN user_invitation.status IS 'Status siklus hidup undangan: PENDING, ACCEPTED, EXPIRED, REVOKED.';
COMMENT ON COLUMN user_invitation.expires_at IS 'Batas waktu kedaluwarsa link undangan.';
COMMENT ON COLUMN user_invitation.invited_by IS 'User admin yang menerbitkan undangan.';
COMMENT ON COLUMN user_invitation.accepted_user_id IS 'User baru yang terbuat setelah onboarding selesai.';
COMMENT ON COLUMN user_invitation.accepted_at IS 'Timestamp saat undangan diterima dan akun diaktifkan.';
COMMENT ON COLUMN user_invitation.created_at IS 'Timestamp pembuatan undangan.';
COMMENT ON COLUMN user_invitation.updated_at IS 'Timestamp pembaruan terakhir undangan.';

-- 2. Tabel cakupan Unit saat undangan
CREATE TABLE user_invitation_unit (
    invitation_id BIGINT NOT NULL REFERENCES user_invitation(invitation_id) ON DELETE CASCADE,
    unit_id       INTEGER NOT NULL REFERENCES unit(unit_id) ON DELETE CASCADE,
    PRIMARY KEY (invitation_id, unit_id)
);

COMMENT ON TABLE user_invitation_unit IS 'Daftar Unit Bisnis yang akan disalin ke user_unit saat undangan diterima.';
COMMENT ON COLUMN user_invitation_unit.invitation_id IS 'Referensi ke user_invitation.';
COMMENT ON COLUMN user_invitation_unit.unit_id IS 'Referensi ke unit bisnis.';

-- 3. Tabel cakupan Site saat undangan
CREATE TABLE user_invitation_site (
    invitation_id BIGINT NOT NULL REFERENCES user_invitation(invitation_id) ON DELETE CASCADE,
    site_id       INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    PRIMARY KEY (invitation_id, site_id)
);

COMMENT ON TABLE user_invitation_site IS 'Daftar Site yang akan disalin ke user_site saat undangan diterima.';
COMMENT ON COLUMN user_invitation_site.invitation_id IS 'Referensi ke user_invitation.';
COMMENT ON COLUMN user_invitation_site.site_id IS 'Referensi ke site/cabang.';

-- 4. Sequence & Tabel password_reset_token
CREATE SEQUENCE IF NOT EXISTS password_reset_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE password_reset_token (
    reset_id   BIGINT PRIMARY KEY DEFAULT nextval('password_reset_id_seq'),
    user_id    BIGINT NOT NULL REFERENCES "user"(user_id) ON DELETE CASCADE,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    used_at    TIMESTAMP,
    request_ip VARCHAR(45),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_password_reset_user_active
    ON password_reset_token (user_id, used_at, expires_at);

COMMENT ON TABLE password_reset_token IS 'Token single-use untuk alur lupa dan reset password pengguna.';
COMMENT ON COLUMN password_reset_token.reset_id IS 'Primary key token reset password.';
COMMENT ON COLUMN password_reset_token.user_id IS 'Referensi ke pengguna pemilik akun.';
COMMENT ON COLUMN password_reset_token.token_hash IS 'Hash SHA-256 (64 hex) dari token reset password acak.';
COMMENT ON COLUMN password_reset_token.expires_at IS 'Batas waktu berlaku token reset password.';
COMMENT ON COLUMN password_reset_token.used_at IS 'Timestamp saat token dipakai (NULL jika belum digunakan).';
COMMENT ON COLUMN password_reset_token.request_ip IS 'Alamat IP pemohon reset password untuk audit keamanan.';
COMMENT ON COLUMN password_reset_token.created_at IS 'Timestamp pembuatan token reset password.';

-- 5. Penyesuaian audit_log untuk event web back-office (non-POS)
CREATE SEQUENCE IF NOT EXISTS audit_log_id_seq START WITH 1 INCREMENT BY 1;

ALTER TABLE audit_log ALTER COLUMN site_id DROP NOT NULL;
ALTER TABLE audit_log ALTER COLUMN terminal_id DROP NOT NULL;

COMMENT ON COLUMN audit_log.site_id IS 'Referensi site POS (NULL apabila aksi berasal dari web back-office pos-admin).';
COMMENT ON COLUMN audit_log.terminal_id IS 'Referensi terminal POS (NULL apabila aksi berasal dari web back-office pos-admin).';
