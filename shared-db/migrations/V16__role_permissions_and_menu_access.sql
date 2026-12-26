-- V16__role_permissions_and_menu_access.sql — Hak akses menu sidebar per Role, allow_web_login, & allow_view_item_cost

ALTER TABLE role
    ADD COLUMN IF NOT EXISTS allow_web_login      BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS allow_view_item_cost BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE IF NOT EXISTS role_menu (
    role_id  SMALLINT    NOT NULL REFERENCES role(role_id) ON DELETE CASCADE,
    menu_key VARCHAR(50) NOT NULL,
    PRIMARY KEY (role_id, menu_key)
);

-- Default flags per system role
UPDATE role SET allow_web_login = TRUE,  allow_view_item_cost = TRUE  WHERE role_id = 1; -- ADMIN
UPDATE role SET allow_web_login = TRUE,  allow_view_item_cost = FALSE WHERE role_id = 2; -- SUPERVISOR
UPDATE role SET allow_web_login = FALSE, allow_view_item_cost = FALSE WHERE role_id = 3; -- CASHIER
UPDATE role SET allow_web_login = TRUE,  allow_view_item_cost = FALSE WHERE role_id = 4; -- PARTNER
UPDATE role SET allow_web_login = TRUE,  allow_view_item_cost = TRUE  WHERE role_id = 5; -- MANAGER

-- Default menu akses per role
INSERT INTO role_menu (role_id, menu_key)
SELECT 1, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'unit', 'partner', 'brand', 'sku',
    'site', 'sitetype', 'sitegrade', 'terminal', 'user',
    'salesperson', 'role', 'promo', 'sitePrice', 'report', 'auditLog'
]) AS m
WHERE EXISTS (SELECT 1 FROM role WHERE role_id = 1)
ON CONFLICT (role_id, menu_key) DO NOTHING;

INSERT INTO role_menu (role_id, menu_key)
SELECT 2, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'sku', 'terminal', 'salesperson',
    'promo', 'sitePrice', 'report', 'auditLog'
]) AS m
WHERE EXISTS (SELECT 1 FROM role WHERE role_id = 2)
ON CONFLICT (role_id, menu_key) DO NOTHING;

INSERT INTO role_menu (role_id, menu_key)
SELECT 4, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'brand', 'sku', 'salesperson', 'promo', 'report'
]) AS m
WHERE EXISTS (SELECT 1 FROM role WHERE role_id = 4)
ON CONFLICT (role_id, menu_key) DO NOTHING;

INSERT INTO role_menu (role_id, menu_key)
SELECT 5, m FROM unnest(ARRAY[
    'dashboard', 'sales', 'unit', 'partner', 'brand', 'sku',
    'site', 'terminal', 'user', 'salesperson', 'promo', 'sitePrice', 'report', 'auditLog'
]) AS m
WHERE EXISTS (SELECT 1 FROM role WHERE role_id = 5)
ON CONFLICT (role_id, menu_key) DO NOTHING;
