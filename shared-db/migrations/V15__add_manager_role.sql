-- V15__add_manager_role.sql — Menambahkan Role MANAGER (role_id = 5)

INSERT INTO role (role_id, role_code, role_name)
VALUES (5, 'MANAGER', 'Manager')
ON CONFLICT (role_id) DO UPDATE
SET role_code = EXCLUDED.role_code,
    role_name = EXCLUDED.role_name;
