package pos.admin.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.dto.PageResponse;

@RestController
@RequestMapping("/api/admin/payment-methods")
public class PaymentMethodController {

    private static final String BASE_SELECT_SQL = """
            SELECT
                pm.paymentmethod_id,
                pm.paymentmethod_code,
                pm.paymentmethod_name,
                pm.is_cash,
                pm.allow_split_default,
                pm.requires_bin,
                pm.is_active,
                COALESCE(bs.binset_count, 0) AS total_binsets,
                COALESCE(pay.tx_count, 0) AS total_tx_count,
                COALESCE(pay.payment_amount, 0) AS total_payment_amount
            FROM paymentmethod pm
            LEFT JOIN (
                SELECT paymentmethod_id, COUNT(*) AS binset_count
                FROM paymentmethod_binset
                GROUP BY paymentmethod_id
            ) bs ON bs.paymentmethod_id = pm.paymentmethod_id
            LEFT JOIN (
                SELECT
                    p.paymentmethod_id,
                    COUNT(DISTINCT p.tx_id) AS tx_count,
                    COALESCE(SUM(p.amount), 0) AS payment_amount
                FROM sales_tx_payment p
                JOIN sales_tx st ON st.tx_id = p.tx_id
                WHERE st.txstatus_id = 1
                GROUP BY p.paymentmethod_id
            ) pay ON pay.paymentmethod_id = pm.paymentmethod_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public PaymentMethodController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<PaymentMethodRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, isActive, params);
        return queryRows(BASE_SELECT_SQL + filterSql + " ORDER BY pm.paymentmethod_id ASC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<PaymentMethodRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM paymentmethod pm WHERE 1=1" + filterSql,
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

        List<PaymentMethodRowDto> rows = queryRows(
                BASE_SELECT_SQL + filterSql + " ORDER BY pm.paymentmethod_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    public PaymentMethodDetailDto findById(@PathVariable Short id) {
        List<PaymentMethodRowDto> rows = queryRows(
                BASE_SELECT_SQL + " AND pm.paymentmethod_id = ?",
                new Object[]{id}
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Metode pembayaran tidak ditemukan");
        }
        PaymentMethodRowDto h = rows.getFirst();

        List<RelatedBinsetDto> binsets = jdbcTemplate.query("""
                SELECT
                    bs.binset_id,
                    bs.binset_name,
                    bs.is_active,
                    (SELECT COUNT(*) FROM bin b WHERE b.binset_id = bs.binset_id) AS total_bins
                FROM paymentmethod_binset pmb
                JOIN binset bs ON bs.binset_id = pmb.binset_id
                WHERE pmb.paymentmethod_id = ?
                ORDER BY bs.binset_id ASC
                """,
                (rs, rowNum) -> new RelatedBinsetDto(
                        rs.getShort("binset_id"),
                        rs.getString("binset_name"),
                        rs.getBoolean("is_active"),
                        rs.getLong("total_bins")
                ),
                id
        );

        List<RelatedPromoPaymentDto> promoPayments = jdbcTemplate.query("""
                SELECT
                    pp.promopayment_id,
                    pp.promopayment_code,
                    pp.promopayment_name,
                    pp.is_always,
                    pp.approval_status,
                    pp.is_active
                FROM promopayment pp
                WHERE pp.paymentmethod_id = ?
                ORDER BY pp.promopayment_id DESC
                """,
                (rs, rowNum) -> new RelatedPromoPaymentDto(
                        rs.getLong("promopayment_id"),
                        rs.getString("promopayment_code"),
                        rs.getString("promopayment_name"),
                        rs.getBoolean("is_always"),
                        rs.getString("approval_status"),
                        rs.getBoolean("is_active")
                ),
                id
        );

        return new PaymentMethodDetailDto(
                h.paymentmethodId(),
                h.paymentmethodCode(),
                h.paymentmethodName(),
                h.isCash(),
                h.allowSplitDefault(),
                h.requiresBin(),
                h.isActive(),
                binsets.size(),
                h.totalTxCount(),
                h.totalPaymentAmount(),
                h.binsetIds(),
                binsets,
                promoPayments
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody PaymentMethodSaveRequest req) {
        String code = req.paymentmethodCode() != null ? req.paymentmethodCode().trim().toUpperCase() : "";
        String name = req.paymentmethodName() != null ? req.paymentmethodName().trim() : "";
        if (code.isEmpty() || name.isEmpty()) {
            return ResponseEntity.badRequest().body("Kode dan nama metode pembayaran wajib diisi.");
        }
        if (code.length() > 20) {
            return ResponseEntity.badRequest().body("Kode metode pembayaran maksimal 20 karakter.");
        }
        if (name.length() > 100) {
            return ResponseEntity.badRequest().body("Nama metode pembayaran maksimal 100 karakter.");
        }
        boolean isCash = Boolean.TRUE.equals(req.isCash());
        boolean allowSplitDefault = req.allowSplitDefault() == null || req.allowSplitDefault();
        boolean requiresBin = Boolean.TRUE.equals(req.requiresBin());
        boolean active = req.isActive() == null || req.isActive();

        List<Short> newBinsetIds = req.binsetIds() != null
                ? req.binsetIds().stream().filter(Objects::nonNull).distinct().toList()
                : List.of();

        try {
            Short id = req.paymentmethodId();
            if (id != null) {
                List<Short> existingBinsetIds = jdbcTemplate.query(
                        "SELECT binset_id FROM paymentmethod_binset WHERE paymentmethod_id = ?",
                        (rs, r) -> rs.getShort("binset_id"),
                        id
                );
                Set<Short> newSet = new LinkedHashSet<>(newBinsetIds);
                List<Short> removedIds = existingBinsetIds.stream().filter(oldId -> !newSet.contains(oldId)).toList();
                if (!removedIds.isEmpty()) {
                    String conflictMsg = checkRemovedBinsetsAgainstExcludedBins(id, removedIds, newBinsetIds);
                    if (conflictMsg != null) {
                        return ResponseEntity.status(HttpStatus.CONFLICT).body(conflictMsg);
                    }
                }

                int updated = jdbcTemplate.update("""
                        UPDATE paymentmethod
                        SET paymentmethod_code  = ?,
                            paymentmethod_name  = ?,
                            is_cash             = ?,
                            allow_split_default = ?,
                            requires_bin        = ?,
                            is_active           = ?
                        WHERE paymentmethod_id = ?
                        """, code, name, isCash, allowSplitDefault, requiresBin, active, id);
                if (updated == 0) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment Method ID tidak ditemukan");
                }
            } else {
                Short nextId = jdbcTemplate.queryForObject(
                        "SELECT GREATEST(nextval('paymentmethod_id_seq')::smallint, COALESCE((SELECT (MAX(paymentmethod_id) + 1)::smallint FROM paymentmethod), 1::smallint))",
                        Short.class
                );
                id = nextId != null ? nextId : (short) 1;
                jdbcTemplate.update("""
                        INSERT INTO paymentmethod (
                            paymentmethod_id, paymentmethod_code, paymentmethod_name,
                            is_cash, allow_split_default, requires_bin, is_active
                        ) VALUES (?, ?, ?, ?, ?, ?, ?)
                        """, id, code, name, isCash, allowSplitDefault, requiresBin, active);
            }

            jdbcTemplate.update("DELETE FROM paymentmethod_binset WHERE paymentmethod_id = ?", id);
            for (Short binsetId : newBinsetIds) {
                jdbcTemplate.update(
                        "INSERT INTO paymentmethod_binset (paymentmethod_id, binset_id) VALUES (?, ?)",
                        id,
                        binsetId
                );
            }

            return ResponseEntity.ok(new PaymentMethodRowDto(
                    id, code, name, isCash, allowSplitDefault, requiresBin, active,
                    newBinsetIds.size(), 0L, BigDecimal.ZERO, newBinsetIds
            ));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode metode pembayaran sudah digunakan atau referensi BIN Set tidak valid.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Short id) {
        try {
            int deleted = jdbcTemplate.update("DELETE FROM paymentmethod WHERE paymentmethod_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Metode pembayaran tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Metode pembayaran tidak dapat dihapus karena masih digunakan oleh Promo Payment atau Transaksi. Silakan nonaktifkan metode pembayaran.");
        }
    }

    private String checkRemovedBinsetsAgainstExcludedBins(
            Short paymentmethodId,
            List<Short> removedIds,
            List<Short> remainingIds
    ) {
        String removedPlaceholders = String.join(",", java.util.Collections.nCopies(removedIds.size(), "?"));
        List<Object> params = new ArrayList<>();
        params.add(paymentmethodId);
        params.addAll(removedIds);

        StringBuilder sql = new StringBuilder("""
                SELECT DISTINCT peb.bin_number, pp.promopayment_code
                FROM promopayment pp
                JOIN promopayment_exclude_bin peb ON peb.promopayment_id = pp.promopayment_id
                JOIN bin b ON b.bin_number = peb.bin_number
                WHERE pp.paymentmethod_id = ?
                  AND pp.is_active = TRUE
                  AND pp.approval_status <> 'REJECTED'
                  AND b.binset_id IN (""").append(removedPlaceholders).append(")");

        if (!remainingIds.isEmpty()) {
            String remPlaceholders = String.join(",", java.util.Collections.nCopies(remainingIds.size(), "?"));
            sql.append("""
                      AND NOT EXISTS (
                          SELECT 1 FROM bin b2
                          WHERE b2.bin_number = peb.bin_number
                            AND b2.binset_id IN (""").append(remPlaceholders).append("))");
            params.addAll(remainingIds);
        }
        sql.append(" ORDER BY peb.bin_number ASC LIMIT 1");

        List<Map<String, Object>> conflicts = jdbcTemplate.queryForList(sql.toString(), params.toArray());
        if (!conflicts.isEmpty()) {
            Map<String, Object> c = conflicts.getFirst();
            return "BIN Set tidak dapat dilepas karena BIN " + c.get("bin_number")
                    + " masih dikecualikan pada Promo Payment aktif (" + c.get("promopayment_code") + ").";
        }
        return null;
    }

    private String buildFilterSql(String q, Boolean isActive, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append(" AND (LOWER(pm.paymentmethod_code) LIKE LOWER(?) OR LOWER(pm.paymentmethod_name) LIKE LOWER(?))");
            params.add(kw);
            params.add(kw);
        }
        if (isActive != null) {
            sql.append(" AND pm.is_active = ?");
            params.add(isActive);
        }
        return sql.toString();
    }

    private List<PaymentMethodRowDto> queryRows(String sql, Object[] args) {
        Map<Short, List<Short>> binsetsByPm = new HashMap<>();
        jdbcTemplate.query(
                "SELECT paymentmethod_id, binset_id FROM paymentmethod_binset ORDER BY binset_id ASC",
                rs -> {
                    binsetsByPm.computeIfAbsent(rs.getShort("paymentmethod_id"), k -> new ArrayList<>())
                            .add(rs.getShort("binset_id"));
                }
        );

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> {
                    short pmId = rs.getShort("paymentmethod_id");
                    return new PaymentMethodRowDto(
                            pmId,
                            rs.getString("paymentmethod_code"),
                            rs.getString("paymentmethod_name"),
                            rs.getBoolean("is_cash"),
                            rs.getBoolean("allow_split_default"),
                            rs.getBoolean("requires_bin"),
                            rs.getBoolean("is_active"),
                            rs.getLong("total_binsets"),
                            rs.getLong("total_tx_count"),
                            rs.getBigDecimal("total_payment_amount"),
                            binsetsByPm.getOrDefault(pmId, List.of())
                    );
                },
                args
        );
    }

    public record PaymentMethodRowDto(
            Short paymentmethodId,
            String paymentmethodCode,
            String paymentmethodName,
            boolean isCash,
            boolean allowSplitDefault,
            boolean requiresBin,
            boolean isActive,
            long totalBinsets,
            long totalTxCount,
            BigDecimal totalPaymentAmount,
            List<Short> binsetIds
    ) {}

    public record RelatedBinsetDto(
            Short binsetId,
            String binsetName,
            boolean isActive,
            long totalBins
    ) {}

    public record RelatedPromoPaymentDto(
            Long promopaymentId,
            String promopaymentCode,
            String promopaymentName,
            boolean isAlways,
            String approvalStatus,
            boolean isActive
    ) {}

    public record PaymentMethodDetailDto(
            Short paymentmethodId,
            String paymentmethodCode,
            String paymentmethodName,
            boolean isCash,
            boolean allowSplitDefault,
            boolean requiresBin,
            boolean isActive,
            long totalBinsets,
            long totalTxCount,
            BigDecimal totalPaymentAmount,
            List<Short> binsetIds,
            List<RelatedBinsetDto> binsets,
            List<RelatedPromoPaymentDto> promoPayments
    ) {}

    public record PaymentMethodSaveRequest(
            Short paymentmethodId,
            String paymentmethodCode,
            String paymentmethodName,
            Boolean isCash,
            Boolean allowSplitDefault,
            Boolean requiresBin,
            Boolean isActive,
            List<Short> binsetIds
    ) {}
}
