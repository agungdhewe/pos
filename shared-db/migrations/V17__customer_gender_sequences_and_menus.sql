-- V17__customer_gender_sequences_and_menus.sql — Field gender (M/F) pada customer, sequence auto-increment, & akses menu baru

-- 1. Tambah kolom gender ('M' atau 'F') pada customer
ALTER TABLE customer
    ADD COLUMN IF NOT EXISTS gender VARCHAR(1);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_customer_gender') THEN
        ALTER TABLE customer ADD CONSTRAINT chk_customer_gender
            CHECK (gender IS NULL OR gender IN ('M', 'F'));
    END IF;
END $$;

UPDATE customer SET gender = 'M' WHERE customer_id IN (2, 4, 6) AND gender IS NULL;
UPDATE customer SET gender = 'F' WHERE customer_id IN (3, 5) AND gender IS NULL;

-- 2. Sequence auto-increment untuk customer, paymentmethod, dan device
CREATE SEQUENCE IF NOT EXISTS customer_id_seq START 1;
SELECT setval('customer_id_seq', GREATEST(COALESCE((SELECT MAX(customer_id) FROM customer), 0), 1), true);
ALTER TABLE customer ALTER COLUMN customer_id SET DEFAULT nextval('customer_id_seq');

CREATE SEQUENCE IF NOT EXISTS paymentmethod_id_seq START 1;
SELECT setval('paymentmethod_id_seq', GREATEST(COALESCE((SELECT MAX(paymentmethod_id) FROM paymentmethod), 0), 1), true);
ALTER TABLE paymentmethod ALTER COLUMN paymentmethod_id SET DEFAULT nextval('paymentmethod_id_seq');

CREATE SEQUENCE IF NOT EXISTS device_id_seq START 1;
SELECT setval('device_id_seq', GREATEST(COALESCE((SELECT MAX(device_id) FROM device), 0), 1), true);
ALTER TABLE device ALTER COLUMN device_id SET DEFAULT nextval('device_id_seq');

-- 3. Default hak akses menu baru (customer, paymentmethod, device, shift) untuk ADMIN, SUPERVISOR, dan MANAGER
INSERT INTO role_menu (role_id, menu_key)
SELECT r.role_id, m
FROM role r
CROSS JOIN unnest(ARRAY['customer', 'paymentmethod', 'device', 'shift']) AS m
WHERE r.role_id IN (1, 2, 5)
ON CONFLICT (role_id, menu_key) DO NOTHING;
