package pos.admin.controller;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports")
public class ReportController {

    private final JdbcTemplate jdbcTemplate;

    public ReportController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/summary")
    public ReportSummaryDto summary(
            @RequestParam(required = false) LocalDate dateFrom,
            @RequestParam(required = false) LocalDate dateTo
    ) {
        StringBuilder dateFilter = new StringBuilder();
        List<Object> params = new ArrayList<>();
        if (dateFrom != null) {
            dateFilter.append(" AND st.tx_date >= ?");
            params.add(Timestamp.valueOf(dateFrom.atStartOfDay()));
        }
        if (dateTo != null) {
            dateFilter.append(" AND st.tx_date < ?");
            params.add(Timestamp.valueOf(dateTo.plusDays(1).atStartOfDay()));
        }

        Integer callerPartnerId = resolveCallerPartnerId();
        if (callerPartnerId != null) {
            List<Object> partnerParams = new ArrayList<>();
            partnerParams.add(callerPartnerId);
            partnerParams.addAll(params);
            List<GroupSummaryDto> bySite = jdbcTemplate.query("""
                    SELECT s.site_code AS label, COUNT(DISTINCT st.tx_id) AS tx_count, COALESCE(SUM(i.subtotal), 0) AS total_amount
                    FROM sales_tx_item i
                    JOIN sales_tx st ON st.tx_id = i.tx_id
                    JOIN site s ON s.site_id = st.site_id
                    WHERE st.txstatus_id = 1
                      AND i.partner_id = ?
                    """ + dateFilter + """
                     GROUP BY s.site_code
                    ORDER BY total_amount DESC
                    """, (rs, rowNum) -> new GroupSummaryDto(
                    rs.getString("label"),
                    rs.getLong("tx_count"),
                    rs.getBigDecimal("total_amount")
            ), partnerParams.toArray());
            return new ReportSummaryDto(bySite, List.of(), List.of(), List.of());
        }

        List<GroupSummaryDto> bySite = jdbcTemplate.query("""
                SELECT s.site_code AS label, COUNT(*) AS tx_count, COALESCE(SUM(st.net_amount), 0) AS total_amount
                FROM sales_tx st
                JOIN site s ON s.site_id = st.site_id
                WHERE st.txstatus_id = 1
                """ + dateFilter + """
                 GROUP BY s.site_code
                ORDER BY total_amount DESC
                """, (rs, rowNum) -> new GroupSummaryDto(
                rs.getString("label"),
                rs.getLong("tx_count"),
                rs.getBigDecimal("total_amount")
        ), params.toArray());

        List<GroupSummaryDto> byCashier = jdbcTemplate.query("""
                SELECT u.full_name AS label, COUNT(*) AS tx_count, COALESCE(SUM(st.net_amount), 0) AS total_amount
                FROM sales_tx st
                JOIN "user" u ON u.user_id = st.cashier_id
                WHERE st.txstatus_id = 1
                """ + dateFilter + """
                 GROUP BY u.full_name
                ORDER BY total_amount DESC
                """, (rs, rowNum) -> new GroupSummaryDto(
                rs.getString("label"),
                rs.getLong("tx_count"),
                rs.getBigDecimal("total_amount")
        ), params.toArray());

        List<GroupSummaryDto> byPaymentMethod = jdbcTemplate.query("""
                SELECT pm.paymentmethod_name AS label, COUNT(*) AS tx_count, COALESCE(SUM(p.amount), 0) AS total_amount
                FROM sales_tx_payment p
                JOIN sales_tx st ON st.tx_id = p.tx_id
                JOIN paymentmethod pm ON pm.paymentmethod_id = p.paymentmethod_id
                WHERE st.txstatus_id = 1
                """ + dateFilter + """
                 GROUP BY pm.paymentmethod_name
                ORDER BY total_amount DESC
                """, (rs, rowNum) -> new GroupSummaryDto(
                rs.getString("label"),
                rs.getLong("tx_count"),
                rs.getBigDecimal("total_amount")
        ), params.toArray());

        StringBuilder shiftDateFilter = new StringBuilder();
        List<Object> shiftParams = new ArrayList<>();
        if (dateFrom != null) {
            shiftDateFilter.append(" AND sh.opened_at >= ?");
            shiftParams.add(Timestamp.valueOf(dateFrom.atStartOfDay()));
        }
        if (dateTo != null) {
            shiftDateFilter.append(" AND sh.opened_at < ?");
            shiftParams.add(Timestamp.valueOf(dateTo.plusDays(1).atStartOfDay()));
        }

        List<ShiftRecapDto> shifts = jdbcTemplate.query("""
                SELECT
                    sh.shift_id,
                    s.site_code,
                    t.terminal_code,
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
                    SELECT shift_id, COUNT(*) AS tx_count, COALESCE(SUM(net_amount), 0) AS total_sales
                    FROM sales_tx
                    WHERE txstatus_id = 1
                    GROUP BY shift_id
                ) tx ON tx.shift_id = sh.shift_id
                LEFT JOIN (
                    SELECT st.shift_id, COALESCE(SUM(p.amount), 0) AS cash_sales
                    FROM sales_tx_payment p
                    JOIN sales_tx st ON st.tx_id = p.tx_id
                    WHERE st.txstatus_id = 1 AND p.paymentmethod_id = 1
                    GROUP BY st.shift_id
                ) cp ON cp.shift_id = sh.shift_id
                WHERE 1=1
                """ + shiftDateFilter + """
                 ORDER BY sh.opened_at DESC
                LIMIT 50
                """, (rs, rowNum) -> {
            BigDecimal openingCash = rs.getBigDecimal("opening_cash");
            BigDecimal closingCash = rs.getBigDecimal("closing_cash");
            BigDecimal cashSales = rs.getBigDecimal("cash_sales");
            BigDecimal variance = closingCash != null
                    ? closingCash.subtract(openingCash.add(cashSales))
                    : null;
            return new ShiftRecapDto(
                    rs.getLong("shift_id"),
                    rs.getString("site_code"),
                    rs.getString("terminal_code"),
                    rs.getString("cashier_name"),
                    rs.getTimestamp("opened_at").toString(),
                    rs.getTimestamp("closed_at") != null ? rs.getTimestamp("closed_at").toString() : null,
                    openingCash,
                    closingCash,
                    rs.getLong("tx_count"),
                    rs.getBigDecimal("total_sales"),
                    variance,
                    rs.getString("shift_status")
            );
        }, shiftParams.toArray());

        return new ReportSummaryDto(bySite, byCashier, byPaymentMethod, shifts);
    }

    @GetMapping("/sales/export")
    public ResponseEntity<byte[]> exportSalesCsv(
            @RequestParam(required = false) LocalDate dateFrom,
            @RequestParam(required = false) LocalDate dateTo
    ) {
        Integer callerPartnerId = resolveCallerPartnerId();
        if (callerPartnerId != null) {
            return exportPartnerSalesCsv(callerPartnerId, dateFrom, dateTo);
        }

        StringBuilder sql = new StringBuilder("""
                SELECT
                    st.tx_number,
                    s.site_code,
                    t.terminal_code,
                    u.full_name AS cashier_name,
                    ts.txstatus_code,
                    st.tx_date,
                    st.gross_amount,
                    st.discount_amount,
                    st.tax_amount,
                    st.net_amount
                FROM sales_tx st
                JOIN site s ON s.site_id = st.site_id
                JOIN terminal t ON t.terminal_id = st.terminal_id
                JOIN txstatus ts ON ts.txstatus_id = st.txstatus_id
                JOIN "user" u ON u.user_id = st.cashier_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (dateFrom != null) {
            sql.append(" AND st.tx_date >= ?");
            params.add(Timestamp.valueOf(dateFrom.atStartOfDay()));
        }
        if (dateTo != null) {
            sql.append(" AND st.tx_date < ?");
            params.add(Timestamp.valueOf(dateTo.plusDays(1).atStartOfDay()));
        }
        sql.append(" ORDER BY st.tx_date DESC");

        StringBuilder csv = new StringBuilder("tx_number,site_code,terminal_code,cashier_name,status,tx_date,gross_amount,discount_amount,tax_amount,net_amount\n");
        jdbcTemplate.query(sql.toString(), rs -> {
            csv.append(escapeCsv(rs.getString("tx_number"))).append(',')
               .append(escapeCsv(rs.getString("site_code"))).append(',')
               .append(escapeCsv(rs.getString("terminal_code"))).append(',')
               .append(escapeCsv(rs.getString("cashier_name"))).append(',')
               .append(escapeCsv(rs.getString("txstatus_code"))).append(',')
               .append(escapeCsv(rs.getTimestamp("tx_date").toString())).append(',')
               .append(rs.getBigDecimal("gross_amount")).append(',')
               .append(rs.getBigDecimal("discount_amount")).append(',')
               .append(rs.getBigDecimal("tax_amount")).append(',')
               .append(rs.getBigDecimal("net_amount")).append('\n');
        }, params.toArray());

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=sales-report.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private ResponseEntity<byte[]> exportPartnerSalesCsv(Integer partnerId, LocalDate dateFrom, LocalDate dateTo) {
        StringBuilder sql = new StringBuilder("""
                SELECT
                    st.tx_number,
                    s.site_code,
                    t.terminal_code,
                    ts.txstatus_code,
                    st.tx_date,
                    i.sku_code,
                    i.sku_name,
                    i.qty,
                    i.sellprice,
                    i.promo_discount,
                    i.tax_amount,
                    i.subtotal
                FROM sales_tx_item i
                JOIN sales_tx st ON st.tx_id = i.tx_id
                JOIN site s ON s.site_id = st.site_id
                JOIN terminal t ON t.terminal_id = st.terminal_id
                JOIN txstatus ts ON ts.txstatus_id = st.txstatus_id
                WHERE i.partner_id = ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(partnerId);
        if (dateFrom != null) {
            sql.append(" AND st.tx_date >= ?");
            params.add(Timestamp.valueOf(dateFrom.atStartOfDay()));
        }
        if (dateTo != null) {
            sql.append(" AND st.tx_date < ?");
            params.add(Timestamp.valueOf(dateTo.plusDays(1).atStartOfDay()));
        }
        sql.append(" ORDER BY st.tx_date DESC, i.tx_item_id ASC");

        StringBuilder csv = new StringBuilder("tx_number,site_code,terminal_code,status,tx_date,sku_code,sku_name,qty,sellprice,promo_discount,tax_amount,subtotal\n");
        jdbcTemplate.query(sql.toString(), rs -> {
            Timestamp txTs = rs.getTimestamp("tx_date");
            csv.append(escapeCsv(rs.getString("tx_number"))).append(',')
               .append(escapeCsv(rs.getString("site_code"))).append(',')
               .append(escapeCsv(rs.getString("terminal_code"))).append(',')
               .append(escapeCsv(rs.getString("txstatus_code"))).append(',')
               .append(escapeCsv(txTs != null ? txTs.toString() : "")).append(',')
               .append(escapeCsv(rs.getString("sku_code"))).append(',')
               .append(escapeCsv(rs.getString("sku_name"))).append(',')
               .append(rs.getBigDecimal("qty")).append(',')
               .append(rs.getBigDecimal("sellprice")).append(',')
               .append(rs.getBigDecimal("promo_discount")).append(',')
               .append(rs.getBigDecimal("tax_amount")).append(',')
               .append(rs.getBigDecimal("subtotal")).append('\n');
        }, params.toArray());

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=sales-report.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private Integer resolveCallerPartnerId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || auth.getName().isBlank()) {
            return null;
        }
        List<Integer> rows = jdbcTemplate.query(
                "SELECT partner_id FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                (rs, rowNum) -> rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                auth.getName()
        );
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private static String escapeCsv(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }

    public record GroupSummaryDto(String label, long txCount, BigDecimal totalAmount) {}

    public record ShiftRecapDto(
            long shiftId,
            String siteCode,
            String terminalCode,
            String cashierName,
            String openedAt,
            String closedAt,
            BigDecimal openingCash,
            BigDecimal closingCash,
            long txCount,
            BigDecimal totalSales,
            BigDecimal variance,
            String shiftStatus
    ) {}

    public record ReportSummaryDto(
            List<GroupSummaryDto> bySite,
            List<GroupSummaryDto> byCashier,
            List<GroupSummaryDto> byPaymentMethod,
            List<ShiftRecapDto> shifts
    ) {}
}
