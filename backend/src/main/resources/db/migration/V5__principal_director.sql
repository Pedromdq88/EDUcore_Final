ALTER TABLE tenants ADD COLUMN principal_director_id VARCHAR(36) NULL;

UPDATE tenants t
JOIN (
    SELECT tenant_id, COALESCE(MIN(CASE WHEN staff_id IS NOT NULL THEN id END), MIN(id)) AS director_id
    FROM auth_users
    WHERE role = 'DIRECTOR' AND enabled = TRUE
    GROUP BY tenant_id
) directors ON directors.tenant_id = t.id
SET t.principal_director_id = directors.director_id;
