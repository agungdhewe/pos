package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.dto.PageResponse;

@RestController
@RequestMapping("/api/admin/shifts")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'CASHIER')")
public class ShiftController {

    private static final String BASE_SELECT_SQL = """
            SELECT
                sh.shift_id,
                sh.site_id,
                s.site_code,
                s.site_name,
                sh.terminal_id,
                t.terminal_code,
                t.terminal_name,
                sh.cashier_id,
                u.username AS cashier_username,
                u.full_name AS cashier_name,
                sh.opened_at,
                sh.closed_at,
                sh.opening_cash,
                sh.closing_cash,
                sh.shift_status,
                COALESCE(tx.tx_count, 0) AS tx_count,
                COALESCE(tx.total_sales, 0) AS total_sales,
                COALESCE(cp.cash_sales, 0) AS cash_sales
            FROM shift sh
            JOIN site s ON s.site_id = sh.site_id
            JOIN terminal t ON t.terminal_id = sh.terminal_id
            JOIN "user" u ON u.user_id = sh.cashier_id
            LEFT JOIN (
                SELECT
                    shift_id,
                    COUNT(*) AS tx_count,
                    COALESCE(SUM(net_amount), 0) AS total_sales
                FROM sales_tx
                WHERE txstatus_id = 1
                GROUP BY shift_id
            ) tx ON tx.shift_id = sh.shift_id
            LEFT JOIN (
                SELECT
                    st.shift_id,
                    COALESCE(SUM(p.amount), 0) AS cash_sales
                FROM sales_tx_payment p
                JOIN sales_tx st ON st.tx_id = p.tx_id
                JOIN paymentmethod pm ON pm.paymentmethod_id = p.paymentmethod_id
                WHERE st.txstatus_id = 1
                  AND (UPPER(pm.paymentmethod_code) = 'CASH' OR p.paymentmethod_id = 1)
                GROUP BY st.shift_id
            ) cp ON cp.shift_id = sh.shift_id
            WHERE 1=1
            """;

    private static final String COUNT_FROM_SQL = """
            SELECT COUNT(*)
            FROM shift sh
            JOIN site s ON s.site_id = sh.site_id
            JOIN terminal t ON t.terminal_id = sh.terminal_id
            JOIN "user" u ON u.user_id = sh.cashier_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public ShiftController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<ShiftRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Short terminalId,
            @RequestParam(required = false) String shiftStatus,
            @RequestParam(required = false) LocalDate dateFrom,
            @RequestParam(required = false) LocalDate dateTo
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, siteId, terminalId, shiftStatus, dateFrom, dateTo, params);
        return queryRows(
                BASE_SELECT_SQL + filterSql + " ORDER BY sh.opened_at DESC, sh.shift_id DESC LIMIT 200",
                params.toArray()
        );
    }

    @GetMapping(params = "page")
    public PageResponse<ShiftRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Short terminalId,
            @RequestParam(required = false) String shiftStatus,
            @RequestParam(required = false) LocalDate dateFrom,
            @RequestParam(required = false) LocalDate dateTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, siteId, terminalId, shiftStatus, dateFrom, dateTo, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                COUNT_FROM_SQL + filterSql,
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

        List<ShiftRowDto> rows = queryRows(
                BASE_SELECT_SQL + filterSql + " ORDER BY sh.opened_at DESC, sh.shift_id DESC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{shiftId}")
    public ShiftDetailDto findById(@PathVariable Long shiftId) {
        List<ShiftRowDto> rows = queryRows(
                BASE_SELECT_SQL + " AND sh.shift_id = ?",
                new Object[]{shiftId}
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Shift tidak ditemukan");
        }
        ShiftRowDto h = rows.getFirst();

        List<Integer> allowedSiteIds = resolveAllowedSiteIds();
        if (allowedSiteIds != null && !allowedSiteIds.isEmpty() && !allowedSiteIds.contains(h.siteId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke shift site ini.");
        }

        List<ShiftPaymentSummaryDto> paymentBreakdown = jdbcTemplate.query("""
                SELECT
                    pm.paymentmethod_code,
                    pm.paymentmethod_name,
                    COUNT(DISTINCT p.tx_id) AS tx_count,
                    COALESCE(SUM(p.amount), 0) AS total_amount
                FROM sales_tx_payment p
                JOIN sales_tx st ON st.tx_id = p.tx_id
                JOIN paymentmethod pm ON pm.paymentmethod_id = p.paymentmethod_id
                WHERE st.shift_id = ? AND st.txstatus_id = 1
                GROUP BY pm.paymentmethod_id, pm.paymentmethod_code, pm.paymentmethod_name
                ORDER BY total_amount DESC
                """,
                (rs, rowNum) -> new ShiftPaymentSummaryDto(
                        rs.getString("paymentmethod_code"),
                        rs.getString("paymentmethod_name"),
                        rs.getLong("tx_count"),
                        rs.getBigDecimal("total_amount")
                ),
                shiftId
        );

        List<ShiftTxDto> transactions = jdbcTemplate.query("""
                SELECT
                    st.tx_id,
                    st.tx_number,
                    st.tx_date,
                    c.customer_name,
                    ts.txstatus_code,
                    st.net_amount
                FROM sales_tx st
                JOIN txstatus ts ON ts.txstatus_id = st.txstatus_id
                LEFT JOIN customer c ON c.customer_id = st.customer_id
                WHERE st.shift_id = ?
                ORDER BY st.tx_date DESC, st.tx_id DESC
                LIMIT 100
                """,
                (rs, rowNum) -> {
                    Timestamp txDate = rs.getTimestamp("tx_date");
                    return new ShiftTxDto(
                            rs.getLong("tx_id"),
                            rs.getString("tx_number"),
                            txDate != null ? txDate.toLocalDateTime().toString() : null,
                            rs.getString("customer_name"),
                            rs.getString("txstatus_code"),
                            rs.getBigDecimal("net_amount")
                    );
                },
                shiftId
        );

        BigDecimal nonCashSales = h.totalSales().subtract(h.cashSales());

        return new ShiftDetailDto(
                h.shiftId(),
                h.siteId(),
                h.siteCode(),
                h.siteName(),
                h.terminalId(),
                h.terminalCode(),
                h.terminalName(),
                h.cashierId(),
                h.cashierUsername(),
                h.cashierName(),
                h.openedAt(),
                h.closedAt(),
                h.openingCash(),
                h.closingCash(),
                h.txCount(),
                h.totalSales(),
                h.cashSales(),
                nonCashSales,
                h.expectedCash(),
                h.variance(),
                h.shiftStatus(),
                paymentBreakdown,
                transactions
        );
    }

    private String buildFilterSql(
            String q,
            Integer siteId,
            Short terminalId,
            String shiftStatus,
            LocalDate dateFrom,
            LocalDate dateTo,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append("""
                     AND (
                        CAST(sh.shift_id AS TEXT) LIKE ?
                        OR LOWER(u.full_name) LIKE LOWER(?)
                        OR LOWER(u.username) LIKE LOWER(?)
                        OR LOWER(t.terminal_code) LIKE LOWER(?)
                        OR LOWER(s.site_code) LIKE LOWER(?)
                     )
                    """);
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }
        if (siteId != null) {
            sql.append(" AND sh.site_id = ?");
            params.add(siteId);
        }
        if (terminalId != null) {
            sql.append(" AND sh.terminal_id = ?");
            params.add(terminalId);
        }
        if (shiftStatus != null && !shiftStatus.isBlank()) {
            sql.append(" AND UPPER(sh.shift_status) = UPPER(?)");
            params.add(shiftStatus.trim());
        }
        if (dateFrom != null) {
            sql.append(" AND sh.opened_at >= ?");
            params.add(Timestamp.valueOf(dateFrom.atStartOfDay()));
        }
        if (dateTo != null) {
            sql.append(" AND sh.opened_at < ?");
            params.add(Timestamp.valueOf(dateTo.plusDays(1).atStartOfDay()));
        }
        List<Integer> allowedSiteIds = resolveAllowedSiteIds();
        if (allowedSiteIds != null && !allowedSiteIds.isEmpty()) {
            sql.append(" AND sh.site_id IN (");
            for (int i = 0; i < allowedSiteIds.size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("?");
                params.add(allowedSiteIds.get(i));
            }
            sql.append(")");
        }
        return sql.toString();
    }

    private List<Integer> resolveAllowedSiteIds() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || auth.getName().isBlank()) {
            return null;
        }
        List<Integer> siteIds = jdbcTemplate.query(
                """
                SELECT us.site_id
                FROM user_site us
                JOIN "user" u ON u.user_id = us.user_id
                WHERE LOWER(u.username) = LOWER(?)
                ORDER BY us.site_id ASC
                """,
                (rs, rowNum) -> rs.getInt("site_id"),
                auth.getName()
        );
        return siteIds.isEmpty() ? null : siteIds;
    }

    private List<ShiftRowDto> queryRows(String sql, Object[] args) {
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> {
                    Timestamp opened = rs.getTimestamp("opened_at");
                    Timestamp closed = rs.getTimestamp("closed_at");
                    BigDecimal openingCash = rs.getBigDecimal("opening_cash");
                    BigDecimal closingCash = rs.getBigDecimal("closing_cash");
                    BigDecimal cashSales = rs.getBigDecimal("cash_sales");
                    BigDecimal expectedCash = openingCash.add(cashSales);
                    BigDecimal variance = closingCash != null ? closingCash.subtract(expectedCash) : null;
                    return new ShiftRowDto(
                            rs.getLong("shift_id"),
                            rs.getInt("site_id"),
                            rs.getString("site_code"),
                            rs.getString("site_name"),
                            rs.getShort("terminal_id"),
                            rs.getString("terminal_code"),
                            rs.getString("terminal_name"),
                            rs.getLong("cashier_id"),
                            rs.getString("cashier_username"),
                            rs.getString("cashier_name"),
                            opened != null ? opened.toLocalDateTime().toString() : null,
                            closed != null ? closed.toLocalDateTime().toString() : null,
                            openingCash,
                            closingCash,
                            rs.getLong("tx_count"),
                            rs.getBigDecimal("total_sales"),
                            cashSales,
                            expectedCash,
                            variance,
                            rs.getString("shift_status")
                    );
                },
                args
        );
    }

    public record ShiftRowDto(
            Long shiftId,
            Integer siteId,
            String siteCode,
            String siteName,
            Short terminalId,
            String terminalCode,
            String terminalName,
            Long cashierId,
            String cashierUsername,
            String cashierName,
            String openedAt,
            String closedAt,
            BigDecimal openingCash,
            BigDecimal closingCash,
            long txCount,
            BigDecimal totalSales,
            BigDecimal cashSales,
            BigDecimal expectedCash,
            BigDecimal variance,
            String shiftStatus
    ) {}

    public record ShiftPaymentSummaryDto(
            String paymentmethodCode,
            String paymentmethodName,
            long txCount,
            BigDecimal totalAmount
    ) {}

    public record ShiftTxDto(
            Long txId,
            String txNumber,
            String txDate,
            String customerName,
            String txstatusCode,
            BigDecimal netAmount
    ) {}

    public record ShiftDetailDto(
            Long shiftId,
            Integer siteId,
            String siteCode,
            String siteName,
            Short terminalId,
            String terminalCode,
            String terminalName,
            Long cashierId,
            String cashierUsername,
            String cashierName,
            String openedAt,
            String closedAt,
            BigDecimal openingCash,
            BigDecimal closingCash,
            long txCount,
            BigDecimal totalSales,
            BigDecimal cashSales,
            BigDecimal nonCashSales,
            BigDecimal expectedCash,
            BigDecimal variance,
            String shiftStatus,
            List<ShiftPaymentSummaryDto> paymentBreakdown,
            List<ShiftTxDto> transactions
    ) {}
}
