package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pos.admin.dto.PageResponse;
import pos.admin.entity.TerminalEntity;
import pos.admin.repository.TerminalRepository;

@RestController
@RequestMapping("/api/admin/terminals")
public class TerminalController {

    private static final String BASE_TERMINALS_SQL = """
            SELECT
                t.terminal_id,
                t.terminal_code,
                t.site_id,
                t.terminal_name,
                t.is_active,
                ts.last_sync_at,
                ts.pos_version,
                COALESCE(ts.last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes', FALSE) AS online,
                COALESCE(tx.tx_count, 0) AS today_tx_count,
                COALESCE(tx.tx_amount, 0) AS today_sales_amount,
                COALESCE(tx.tx_qty, 0) AS today_sales_qty
            FROM terminal t
            LEFT JOIN terminal_status ts ON ts.terminal_id = t.terminal_id
            LEFT JOIN (
                SELECT
                    st.terminal_id,
                    COUNT(DISTINCT st.tx_id) AS tx_count,
                    COALESCE(SUM(st.net_amount), 0) AS tx_amount,
                    COALESCE(SUM(i.qty), 0) AS tx_qty
                FROM sales_tx st
                LEFT JOIN sales_tx_item i ON i.tx_id = st.tx_id
                WHERE st.tx_date >= CURRENT_DATE AND st.txstatus_id = 1
                GROUP BY st.terminal_id
            ) tx ON tx.terminal_id = t.terminal_id
            """;

    private final TerminalRepository terminalRepository;
    private final JdbcTemplate jdbcTemplate;

    public TerminalController(TerminalRepository terminalRepository, JdbcTemplate jdbcTemplate) {
        this.terminalRepository = terminalRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public List<TerminalRowDto> findAll(
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Boolean isActive
    ) {
        java.util.List<Object> params = new java.util.ArrayList<>();
        String whereClause = buildFilterClause(siteId, isActive, params);
        return jdbcTemplate.query(
                BASE_TERMINALS_SQL + whereClause + " ORDER BY t.terminal_id ASC",
                this::mapRow,
                params.toArray()
        );
    }

    @GetMapping(params = "page")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR')")
    public PageResponse<TerminalRowDto> findPaged(
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        java.util.List<Object> filterParams = new java.util.ArrayList<>();
        String whereClause = buildFilterClause(siteId, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM terminal t" + whereClause,
                Long.class,
                filterParams.toArray()
        );
        long totalElements = countRes != null ? countRes : 0L;
        int totalPages = PageResponse.calcTotalPages(totalElements, safeSize);
        int safePage = PageResponse.clampPage(page, totalPages);
        long offset = (long) safePage * safeSize;

        java.util.List<Object> dataParams = new java.util.ArrayList<>(filterParams);
        dataParams.add(safeSize);
        dataParams.add(offset);

        List<TerminalRowDto> rows = jdbcTemplate.query(
                BASE_TERMINALS_SQL + whereClause + " ORDER BY t.terminal_id ASC LIMIT ? OFFSET ?",
                this::mapRow,
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    private String buildFilterClause(Integer siteId, Boolean isActive, java.util.List<Object> params) {
        StringBuilder sql = new StringBuilder(" WHERE 1=1");
        if (siteId != null) {
            sql.append(" AND t.site_id = ?");
            params.add(siteId);
        }
        if (isActive != null) {
            sql.append(" AND t.is_active = ?");
            params.add(isActive);
        }
        return sql.toString();
    }

    private TerminalRowDto mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp sync = rs.getTimestamp("last_sync_at");
        return new TerminalRowDto(
                rs.getShort("terminal_id"),
                rs.getString("terminal_code"),
                rs.getInt("site_id"),
                rs.getString("terminal_name"),
                rs.getBoolean("is_active"),
                rs.getBoolean("online"),
                sync != null ? sync.toLocalDateTime().toString() : null,
                rs.getString("pos_version"),
                rs.getLong("today_tx_count"),
                rs.getBigDecimal("today_sales_amount"),
                rs.getBigDecimal("today_sales_qty")
        );
    }

    public record TerminalRowDto(
            Short terminalId,
            String terminalCode,
            Integer siteId,
            String terminalName,
            Boolean isActive,
            Boolean online,
            String lastSyncAt,
            String posVersion,
            Long todayTxCount,
            BigDecimal todaySalesAmount,
            BigDecimal todaySalesQty
    ) {
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public TerminalEntity save(@RequestBody TerminalEntity terminal) {
        return terminalRepository.save(Objects.requireNonNull(terminal));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Short id) {
        try {
            terminalRepository.deleteById(Objects.requireNonNull(id));
            terminalRepository.flush();
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Terminal tidak dapat dihapus karena masih direferensikan oleh data lain.");
        }
    }
}
