package pos.admin.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/audit-logs")
public class AuditLogController {

    private static final String LIST_SQL = """
            SELECT
                a.audit_id,
                s.site_code,
                t.terminal_code,
                u.username,
                a.action,
                a.entity_name,
                a.entity_id,
                a.reason,
                a.created_at
            FROM audit_log a
            JOIN site s ON s.site_id = a.site_id
            JOIN terminal t ON t.terminal_id = a.terminal_id
            JOIN "user" u ON u.user_id = a.user_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public AuditLogController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<AuditLogDto> findAll(
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) String action
    ) {
        StringBuilder sql = new StringBuilder(LIST_SQL);
        List<Object> params = new ArrayList<>();
        if (siteId != null) {
            sql.append(" AND a.site_id = ?");
            params.add(siteId);
        }
        if (action != null && !action.isBlank()) {
            sql.append(" AND LOWER(a.action) LIKE LOWER(?)");
            params.add("%" + action.trim() + "%");
        }
        sql.append(" ORDER BY a.created_at DESC LIMIT 200");

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new AuditLogDto(
                rs.getLong("audit_id"),
                rs.getString("site_code"),
                rs.getString("terminal_code"),
                rs.getString("username"),
                rs.getString("action"),
                rs.getString("entity_name"),
                rs.getString("entity_id"),
                rs.getString("reason"),
                rs.getTimestamp("created_at").toLocalDateTime()
        ), params.toArray());
    }

    public record AuditLogDto(
            Long auditId,
            String siteCode,
            String terminalCode,
            String username,
            String action,
            String entityName,
            String entityId,
            String reason,
            LocalDateTime createdAt
    ) {}
}
