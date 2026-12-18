package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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
            SELECT tx_item_id, sku_code, sku_name, qty, sellprice, promo_discount, tax_amount, subtotal
            FROM sales_tx_item
            WHERE tx_id = ?
            ORDER BY tx_item_id ASC
            """;

    private static final String SALES_PAYMENTS_SQL = """
            SELECT p.tx_payment_id, pm.paymentmethod_name, p.amount, p.reference_no, p.paid_at
            FROM sales_tx_payment p
            JOIN paymentmethod pm ON pm.paymentmethod_id = p.paymentmethod_id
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
        StringBuilder sql = new StringBuilder(SALES_LIST_SQL);
        List<Object> params = new ArrayList<>();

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

        sql.append(" ORDER BY st.tx_date DESC, st.tx_id DESC LIMIT 200");

        return jdbcTemplate.query(
                sql.toString(),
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
                params.toArray()
        );
    }

    @GetMapping("/{txId}")
    public Map<String, Object> findDetail(@PathVariable Long txId) {
        List<SalesItemDto> items = jdbcTemplate.query(
                SALES_ITEMS_SQL,
                (rs, rowNum) -> new SalesItemDto(
                        rs.getLong("tx_item_id"),
                        rs.getString("sku_code"),
                        rs.getString("sku_name"),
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
                            paidAt != null ? paidAt.toLocalDateTime().toString() : null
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
            String paidAt
    ) {
    }
}
