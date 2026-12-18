-- V8__user_site.sql — Relasi User <-> Site (1 User dapat mengelola lebih dari 1 Site)

CREATE TABLE IF NOT EXISTS user_site (
    user_id BIGINT  NOT NULL REFERENCES "user"(user_id) ON DELETE CASCADE,
    site_id INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, site_id)
);

-- Sample data user_site
INSERT INTO user_site (user_id, site_id) VALUES
(1, 1),
(1, 2),
(1, 3),
(1, 4),
(2, 1),
(2, 2),
(3, 1),
(4, 1),
(4, 4)
ON CONFLICT (user_id, site_id) DO NOTHING;
