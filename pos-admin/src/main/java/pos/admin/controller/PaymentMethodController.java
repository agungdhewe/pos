package pos.admin.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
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
                pm.is_active,
                COALESCE(dc.device_count, 0) AS total_devices,
                COALESCE(pay.tx_count, 0) AS total_tx_count,
                COALESCE(pay.payment_amount, 0) AS total_payment_amount
            FROM paymentmethod pm
            LEFT JOIN (
                SELECT paymentmethod_id, COUNT(*) AS device_count
                FROM device
                GROUP BY paymentmethod_id
            ) dc ON dc.paymentmethod_id = pm.paymentmethod_id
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

        List<RelatedDeviceDto> devices = jdbcTemplate.query("""
                SELECT
                    d.device_id,
                    d.device_code,
                    d.device_name,
                    d.site_id,
                    s.site_code,
                    s.site_name,
                    d.is_active
                FROM device d
                JOIN site s ON s.site_id = d.site_id
                WHERE d.paymentmethod_id = ?
                ORDER BY s.site_code ASC, d.device_code ASC
                """,
                (rs, rowNum) -> new RelatedDeviceDto(
                        rs.getInt("device_id"),
                        rs.getString("device_code"),
                        rs.getString("device_name"),
                        rs.getInt("site_id"),
                        rs.getString("site_code"),
                        rs.getString("site_name"),
                        rs.getBoolean("is_active")
                ),
                id
        );

        return new PaymentMethodDetailDto(
                h.paymentmethodId(),
                h.paymentmethodCode(),
                h.paymentmethodName(),
                h.isActive(),
                devices.size(),
                h.totalTxCount(),
                h.totalPaymentAmount(),
                devices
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
        boolean active = req.isActive() == null || req.isActive();

        try {
            Short id = req.paymentmethodId();
            if (id != null) {
                int updated = jdbcTemplate.update("""
                        UPDATE paymentmethod
                        SET paymentmethod_code = ?,
                            paymentmethod_name = ?,
                            is_active          = ?
                        WHERE paymentmethod_id = ?
                        """, code, name, active, id);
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
                        INSERT INTO paymentmethod (paymentmethod_id, paymentmethod_code, paymentmethod_name, is_active)
                        VALUES (?, ?, ?, ?)
                        """, id, code, name, active);
            }
            return ResponseEntity.ok(new PaymentMethodRowDto(id, code, name, active, 0L, 0L, BigDecimal.ZERO));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode metode pembayaran sudah digunakan.");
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
                    .body("Metode pembayaran tidak dapat dihapus karena masih digunakan oleh Device atau Transaksi. Silakan nonaktifkan metode pembayaran.");
        }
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
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new PaymentMethodRowDto(
                        rs.getShort("paymentmethod_id"),
                        rs.getString("paymentmethod_code"),
                        rs.getString("paymentmethod_name"),
                        rs.getBoolean("is_active"),
                        rs.getLong("total_devices"),
                        rs.getLong("total_tx_count"),
                        rs.getBigDecimal("total_payment_amount")
                ),
                args
        );
    }

    public record PaymentMethodRowDto(
            Short paymentmethodId,
            String paymentmethodCode,
            String paymentmethodName,
            boolean isActive,
            long totalDevices,
            long totalTxCount,
            BigDecimal totalPaymentAmount
    ) {}

    public record RelatedDeviceDto(
            Integer deviceId,
            String deviceCode,
            String deviceName,
            Integer siteId,
            String siteCode,
            String siteName,
            boolean isActive
    ) {}

    public record PaymentMethodDetailDto(
            Short paymentmethodId,
            String paymentmethodCode,
            String paymentmethodName,
            boolean isActive,
            long totalDevices,
            long totalTxCount,
            BigDecimal totalPaymentAmount,
            List<RelatedDeviceDto> devices
    ) {}

    public record PaymentMethodSaveRequest(
            Short paymentmethodId,
            String paymentmethodCode,
            String paymentmethodName,
            Boolean isActive
    ) {}
}
