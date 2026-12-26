-- V8__user_site.sql — Relasi User <-> Site (1 User dapat mengelola lebih dari 1 Site)

CREATE TABLE IF NOT EXISTS user_site (
    user_id BIGINT  NOT NULL REFERENCES "user"(user_id) ON DELETE CASCADE,
    site_id INTEGER NOT NULL REFERENCES site(site_id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, site_id)
);

-- Sample data user_site
INSERT INTO user_site (user_id, site_id)
SELECT v.user_id, v.site_id
FROM (VALUES (1, 1), (1, 2), (1, 3), (1, 4), (2, 1), (2, 2), (3, 1), (4, 1), (4, 4)) AS v(user_id, site_id)
WHERE EXISTS (SELECT 1 FROM "user" u WHERE u.user_id = v.user_id)
  AND EXISTS (SELECT 1 FROM site s WHERE s.site_id = v.site_id)
ON CONFLICT (user_id, site_id) DO NOTHING;
