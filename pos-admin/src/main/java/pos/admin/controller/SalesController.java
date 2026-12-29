package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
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
@RequestMapping("/api/admin/sales")
public class SalesController {

    private static final String SALES_LIST_SQL = """
            SELECT
                st.tx_id,
                st.tx_number,
                st.site_id,
                s.site_code,
                t.terminal_code,
                u.full_name AS cashier_name,
                st.txstatus_id,
                ts.txstatus_code,
                st.tx_date,
                st.gross_amount,
                st.discount_amount,
                st.tax_amount,
                st.net_amount,
                st.pos_version
            FROM sales_tx st
            JOIN site s ON s.site_id = st.site_id
            JOIN terminal t ON t.terminal_id = st.terminal_id
            JOIN txstatus ts ON ts.txstatus_id = st.txstatus_id
            JOIN "user" u ON u.user_id = st.cashier_id
            WHERE 1=1
            """;

    private static final String SALES_ITEMS_SQL = """
            SELECT
                i.tx_item_id,
                i.sku_code,
                i.sku_name,
                i.partner_id,
                p.partner_name,
                i.qty,
                i.sellprice,
                i.promo_discount,
                i.tax_amount,
                i.subtotal
            FROM sales_tx_item i
            LEFT JOIN partner p ON p.partner_id = i.partner_id
            WHERE i.tx_id = ?
            ORDER BY i.tx_item_id ASC
            """;

    private static final String SALES_ITEMS_BY_PARTNER_SQL = """
            SELECT
                i.tx_item_id,
                i.sku_code,
                i.sku_name,
                i.partner_id,
                p.partner_name,
                i.qty,
                i.sellprice,
                i.promo_discount,
                i.tax_amount,
                i.subtotal
            FROM sales_tx_item i
            LEFT JOIN partner p ON p.partner_id = i.partner_id
            WHERE i.tx_id = ? AND i.partner_id = ?
            ORDER BY i.tx_item_id ASC
            """;

    private static final String SALES_PAYMENTS_SQL = """
            SELECT
                p.tx_payment_id,
                pm.paymentmethod_name,
                p.amount,
                p.reference_no,
                p.paid_at,
                p.bin_prefix,
                p.promopayment_id,
                pp.promopayment_code,
                pp.promopayment_name,
                COALESCE(p.payment_discount_amount, 0) AS payment_discount_amount
            FROM sales_tx_payment p
            JOIN paymentmethod pm ON pm.paymentmethod_id = p.paymentmethod_id
            LEFT JOIN promopayment pp ON pp.promopayment_id = p.promopayment_id
            WHERE p.tx_id = ?
            ORDER BY p.tx_payment_id ASC
            """;

    private final JdbcTemplate jdbcTemplate;

    public SalesController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<SalesTxSummaryDto> findAll(
            @RequestParam(required = false) String txNumber,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Short terminalId,
            @RequestParam(required = false) LocalDate dateFrom,
            @RequestParam(required = false) LocalDate dateTo,
            @RequestParam(required = false) Short txstatusId
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(txNumber, siteId, terminalId, dateFrom, dateTo, txstatusId, params);
        return querySales(
                SALES_LIST_SQL + filterSql + " ORDER BY st.tx_date DESC, st.tx_id DESC LIMIT 200",
                params.toArray()
        );
    }

    @GetMapping(params = "page")
    public PageResponse<SalesTxSummaryDto> findPaged(
            @RequestParam(required = false) String txNumber,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Short terminalId,
            @RequestParam(required = false) LocalDate dateFrom,
            @RequestParam(required = false) LocalDate dateTo,
            @RequestParam(required = false) Short txstatusId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(txNumber, siteId, terminalId, dateFrom, dateTo, txstatusId, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sales_tx st WHERE 1=1" + filterSql,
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

        List<SalesTxSummaryDto> rows = querySales(
                SALES_LIST_SQL + filterSql + " ORDER BY st.tx_date DESC, st.tx_id DESC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    private String buildFilterSql(
            String txNumber,
            Integer siteId,
            Short terminalId,
            LocalDate dateFrom,
            LocalDate dateTo,
            Short txstatusId,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder();
        if (txNumber != null && !txNumber.isBlank()) {
            sql.append(" AND LOWER(st.tx_number) LIKE LOWER(?)");
            params.add("%" + txNumber.trim() + "%");
        }
        if (siteId != null) {
            sql.append(" AND st.site_id = ?");
            params.add(siteId);
        }
        if (terminalId != null) {
            sql.append(" AND st.terminal_id = ?");
            params.add(terminalId);
        }
        if (dateFrom != null) {
            sql.append(" AND st.tx_date >= ?");
            params.add(Timestamp.valueOf(dateFrom.atStartOfDay()));
        }
        if (dateTo != null) {
            sql.append(" AND st.tx_date < ?");
            params.add(Timestamp.valueOf(dateTo.plusDays(1).atStartOfDay()));
        }
        if (txstatusId != null) {
            sql.append(" AND st.txstatus_id = ?");
            params.add(txstatusId);
        }
        List<Integer> allowedSiteIds = resolveAllowedSiteIds();
        if (allowedSiteIds != null && !allowedSiteIds.isEmpty()) {
            sql.append(" AND st.site_id IN (");
            for (int i = 0; i < allowedSiteIds.size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("?");
                params.add(allowedSiteIds.get(i));
            }
            sql.append(")");
        }
        Integer callerPartnerId = resolveCallerPartnerId();
        if (callerPartnerId != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM sales_tx_item i WHERE i.tx_id = st.tx_id AND i.partner_id = ?)");
            params.add(callerPartnerId);
        }
        return sql.toString();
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

    private List<SalesTxSummaryDto> querySales(String sql, Object[] args) {
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> {
                    Timestamp txDate = rs.getTimestamp("tx_date");
                    return new SalesTxSummaryDto(
                            rs.getLong("tx_id"),
                            rs.getString("tx_number"),
                            rs.getInt("site_id"),
                            rs.getString("site_code"),
                            rs.getString("terminal_code"),
                            rs.getString("cashier_name"),
                            rs.getShort("txstatus_id"),
                            rs.getString("txstatus_code"),
                            txDate != null ? txDate.toLocalDateTime().toString() : null,
                            rs.getBigDecimal("gross_amount"),
                            rs.getBigDecimal("discount_amount"),
                            rs.getBigDecimal("tax_amount"),
                            rs.getBigDecimal("net_amount"),
                            rs.getString("pos_version")
                    );
                },
                args
        );
    }

    @GetMapping("/{txId}")
    public Map<String, Object> findDetail(@PathVariable Long txId) {
        List<Integer> allowedSiteIds = resolveAllowedSiteIds();
        if (allowedSiteIds != null && !allowedSiteIds.isEmpty()) {
            List<Integer> txSites = jdbcTemplate.query(
                    "SELECT site_id FROM sales_tx WHERE tx_id = ?",
                    (rs, rowNum) -> rs.getInt("site_id"),
                    txId
            );
            if (!txSites.isEmpty() && !allowedSiteIds.contains(txSites.getFirst())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke transaksi site ini.");
            }
        }
        Integer callerPartnerId = resolveCallerPartnerId();
        if (callerPartnerId != null) {
            List<SalesItemDto> partnerItems = jdbcTemplate.query(
                    SALES_ITEMS_BY_PARTNER_SQL,
                    (rs, rowNum) -> new SalesItemDto(
                            rs.getLong("tx_item_id"),
                            rs.getString("sku_code"),
                            rs.getString("sku_name"),
                            rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                            rs.getString("partner_name"),
                            rs.getBigDecimal("qty"),
                            rs.getBigDecimal("sellprice"),
                            rs.getBigDecimal("promo_discount"),
                            rs.getBigDecimal("tax_amount"),
                            rs.getBigDecimal("subtotal")
                    ),
                    txId,
                    callerPartnerId
            );
            if (partnerItems.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke transaksi ini.");
            }
            BigDecimal partnerSubtotal = partnerItems.stream()
                    .map(SalesItemDto::subtotal)
                    .filter(val -> val != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return Map.of(
                    "items", partnerItems,
                    "payments", List.of(),
                    "partnerSubtotal", partnerSubtotal
            );
        }

        List<SalesItemDto> items = jdbcTemplate.query(
                SALES_ITEMS_SQL,
                (rs, rowNum) -> new SalesItemDto(
                        rs.getLong("tx_item_id"),
                        rs.getString("sku_code"),
                        rs.getString("sku_name"),
                        rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                        rs.getString("partner_name"),
                        rs.getBigDecimal("qty"),
                        rs.getBigDecimal("sellprice"),
                        rs.getBigDecimal("promo_discount"),
                        rs.getBigDecimal("tax_amount"),
                        rs.getBigDecimal("subtotal")
                ),
                txId
        );

        List<SalesPaymentDto> payments = jdbcTemplate.query(
                SALES_PAYMENTS_SQL,
                (rs, rowNum) -> {
                    Timestamp paidAt = rs.getTimestamp("paid_at");
                    return new SalesPaymentDto(
                            rs.getLong("tx_payment_id"),
                            rs.getString("paymentmethod_name"),
                            rs.getBigDecimal("amount"),
                            rs.getString("reference_no"),
                            paidAt != null ? paidAt.toLocalDateTime().toString() : null,
                            rs.getString("bin_prefix"),
                            rs.getObject("promopayment_id") != null ? rs.getLong("promopayment_id") : null,
                            rs.getString("promopayment_code"),
                            rs.getString("promopayment_name"),
                            rs.getBigDecimal("payment_discount_amount")
                    );
                },
                txId
        );

        return Map.of("items", items, "payments", payments);
    }

    public record SalesTxSummaryDto(
            Long txId,
            String txNumber,
            Integer siteId,
            String siteCode,
            String terminalCode,
            String cashierName,
            Short txstatusId,
            String txstatusCode,
            String txDate,
            BigDecimal grossAmount,
            BigDecimal discountAmount,
            BigDecimal taxAmount,
            BigDecimal netAmount,
            String posVersion
    ) {
    }

    public record SalesItemDto(
            Long txItemId,
            String skuCode,
            String skuName,
            Integer partnerId,
            String partnerName,
            BigDecimal qty,
            BigDecimal sellprice,
            BigDecimal promoDiscount,
            BigDecimal taxAmount,
            BigDecimal subtotal
    ) {
    }

    public record SalesPaymentDto(
            Long txPaymentId,
            String paymentMethodName,
            BigDecimal amount,
            String referenceNo,
            String paidAt,
            String binPrefix,
            Long promopaymentId,
            String promopaymentCode,
            String promopaymentName,
            BigDecimal paymentDiscountAmount
    ) {
    }
}
