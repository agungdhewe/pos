package pos.admin.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pos.admin.dto.PageResponse;

@RestController
@RequestMapping("/api/admin/audit-logs")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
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
            LEFT JOIN site s ON s.site_id = a.site_id
            LEFT JOIN terminal t ON t.terminal_id = a.terminal_id
            LEFT JOIN "user" u ON u.user_id = a.user_id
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
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(siteId, action, params);
        return queryAuditLogs(LIST_SQL + filterSql + " ORDER BY a.created_at DESC LIMIT 200", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<AuditLogDto> findPaged(
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) String action,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(siteId, action, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_log a WHERE 1=1" + filterSql,
                Long.class,
                filterParams.toArray()
        );
        long totalElements = countRes != null ? countRes : 0L;
        int totalPages = PageResponse.calcTotalPages(totalElements, safeSize);
        int safePage = PageResponse.clampPage(page, totalPages);
        long offset = (long) safePage * safeSize;

        List<Object> dataParams = new ArrayList<>(filterParams);
        dataParams.add(safeSize);
        dataParams.add(offset);

        List<AuditLogDto> rows = queryAuditLogs(
                LIST_SQL + filterSql + " ORDER BY a.created_at DESC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    private String buildFilterSql(Integer siteId, String action, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        if (siteId != null) {
            sql.append(" AND a.site_id = ?");
            params.add(siteId);
        }
        if (action != null && !action.isBlank()) {
            sql.append(" AND LOWER(a.action) LIKE LOWER(?)");
            params.add("%" + action.trim() + "%");
        }
        return sql.toString();
    }

    private List<AuditLogDto> queryAuditLogs(String sql, Object[] args) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            var createdTs = rs.getTimestamp("created_at");
            return new AuditLogDto(
                    rs.getLong("audit_id"),
                    rs.getString("site_code"),
                    rs.getString("terminal_code"),
                    rs.getString("username"),
                    rs.getString("action"),
                    rs.getString("entity_name"),
                    rs.getString("entity_id"),
                    rs.getString("reason"),
                    createdTs != null ? createdTs.toLocalDateTime() : null
            );
        }, args);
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
