-- V6__user_email_and_salesperson_seq.sql — Email pada "user" & auto-increment/metadata pada salesperson

-- 1. Tambah kolom email pada "user"
ALTER TABLE "user"
    ADD COLUMN IF NOT EXISTS email VARCHAR(100);

CREATE UNIQUE INDEX IF NOT EXISTS uq_user_email_lower
    ON "user" (LOWER(email))
    WHERE email IS NOT NULL AND email <> '';

UPDATE "user" SET email = 'admin@metroindonesia.com'   WHERE user_id = 1 AND email IS NULL;
UPDATE "user" SET email = 'spv01@metroindonesia.com'   WHERE user_id = 2 AND email IS NULL;
UPDATE "user" SET email = 'kasir01@metroindonesia.com' WHERE user_id = 3 AND email IS NULL;
UPDATE "user" SET email = 'spv02@metroindonesia.com'   WHERE user_id = 4 AND email IS NULL;

-- 2. Sequence & kolom sync/audit pada salesperson
ALTER TABLE salesperson
    ADD COLUMN IF NOT EXISTS updated_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS sync_version BIGINT NOT NULL DEFAULT 1;

CREATE SEQUENCE IF NOT EXISTS salesperson_id_seq START 1;

INSERT INTO salesperson (salesperson_id, salesperson_code, salesperson_name, site_id, is_active, sync_version) VALUES
(4, 'SPG-04', 'Fajar Nugroho', 4, TRUE, 4)
ON CONFLICT (salesperson_id) DO NOTHING;

SELECT setval('salesperson_id_seq', GREATEST(COALESCE((SELECT MAX(salesperson_id) FROM salesperson), 0), 1), true);

ALTER TABLE salesperson ALTER COLUMN salesperson_id SET DEFAULT nextval('salesperson_id_seq');
