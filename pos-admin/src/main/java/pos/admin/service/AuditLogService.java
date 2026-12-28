package pos.admin.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AuditLogService {

    private final JdbcTemplate jdbcTemplate;

    public AuditLogService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void recordWebAudit(Long userId, String action, String entityName, String entityId, String reason) {
        if (userId == null) return;
        Long nextId = jdbcTemplate.queryForObject(
                "SELECT GREATEST(nextval('audit_log_id_seq'), COALESCE((SELECT MAX(audit_id) + 1 FROM audit_log), 1))",
                Long.class
        );
        long auditId = nextId != null ? nextId : 1L;
        jdbcTemplate.update(
                """
                INSERT INTO audit_log (audit_id, site_id, terminal_id, user_id, action, entity_name, entity_id, reason, created_at)
                VALUES (?, NULL, NULL, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                """,
                auditId,
                userId,
                action,
                entityName,
                entityId,
                reason
        );
    }
}
