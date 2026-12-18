-- V2__brand_table.sql — Master Brand table
CREATE TABLE IF NOT EXISTS brand (
    brand_id   INTEGER PRIMARY KEY,
    brand_code VARCHAR(30) NOT NULL UNIQUE,
    brand_name VARCHAR(100) NOT NULL,
    is_active  BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO brand (brand_id, brand_code, brand_name, is_active) VALUES
(101, 'GEOX', 'GEOX', TRUE)
ON CONFLICT (brand_id) DO NOTHING;
