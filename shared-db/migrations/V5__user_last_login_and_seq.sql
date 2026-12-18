-- V5__user_last_login_and_seq.sql — Auto-increment sequence & last_login_at tracking for "user"

ALTER TABLE "user"
    ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS updated_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

CREATE SEQUENCE IF NOT EXISTS user_id_seq START 1;

SELECT setval('user_id_seq', GREATEST(COALESCE((SELECT MAX(user_id) FROM "user"), 0), 1), true);

ALTER TABLE "user" ALTER COLUMN user_id SET DEFAULT nextval('user_id_seq');

-- Sample last_login_at untuk data development
UPDATE "user" SET last_login_at = CURRENT_TIMESTAMP - INTERVAL '10 minutes' WHERE user_id = 1 AND last_login_at IS NULL;
UPDATE "user" SET last_login_at = CURRENT_TIMESTAMP - INTERVAL '2 hours'    WHERE user_id = 2 AND last_login_at IS NULL;
UPDATE "user" SET last_login_at = CURRENT_TIMESTAMP - INTERVAL '1 day'      WHERE user_id = 3 AND last_login_at IS NULL;
