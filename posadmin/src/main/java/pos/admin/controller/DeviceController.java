package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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
@RequestMapping("/api/admin/devices")
public class DeviceController {

    private static final String BASE_SELECT_SQL = """
            SELECT
                d.device_id,
                d.device_code,
                d.device_name,
                d.site_id,
                s.site_code,
                s.site_name,
                d.paymentmethod_id,
                pm.paymentmethod_code,
                pm.paymentmethod_name,
                d.is_active,
                COALESCE(pay.tx_count, 0) AS total_tx_count,
                COALESCE(pay.payment_amount, 0) AS total_payment_amount
            FROM device d
            JOIN site s ON s.site_id = d.site_id
            JOIN paymentmethod pm ON pm.paymentmethod_id = d.paymentmethod_id
            LEFT JOIN (
                SELECT
                    p.device_id,
                    COUNT(DISTINCT p.tx_id) AS tx_count,
                    COALESCE(SUM(p.amount), 0) AS payment_amount
                FROM sales_tx_payment p
                JOIN sales_tx st ON st.tx_id = p.tx_id
                WHERE st.txstatus_id = 1 AND p.device_id IS NOT NULL
                GROUP BY p.device_id
            ) pay ON pay.device_id = d.device_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public DeviceController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<DeviceRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Short paymentmethodId,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, siteId, paymentmethodId, isActive, params);
        return queryRows(BASE_SELECT_SQL + filterSql + " ORDER BY d.device_id ASC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<DeviceRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Short paymentmethodId,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, siteId, paymentmethodId, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM device d WHERE 1=1" + filterSql,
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

        List<DeviceRowDto> rows = queryRows(
                BASE_SELECT_SQL + filterSql + " ORDER BY d.device_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    public DeviceDetailDto findById(@PathVariable Integer id) {
        List<DeviceRowDto> rows = queryRows(
                BASE_SELECT_SQL + " AND d.device_id = ?",
                new Object[]{id}
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Device tidak ditemukan");
        }
        DeviceRowDto h = rows.getFirst();

        List<Integer> allowedSiteIds = resolveAllowedSiteIds();
        if (allowedSiteIds != null && !allowedSiteIds.isEmpty() && !allowedSiteIds.contains(h.siteId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke device cabang ini.");
        }

        List<DevicePaymentTxDto> payments = jdbcTemplate.query("""
                SELECT
                    p.tx_payment_id,
                    st.tx_id,
                    st.tx_number,
                    t.terminal_code,
                    p.reference_no,
                    p.amount,
                    p.paid_at,
                    ts.txstatus_code
                FROM sales_tx_payment p
                JOIN sales_tx st ON st.tx_id = p.tx_id
                JOIN terminal t ON t.terminal_id = st.terminal_id
                JOIN txstatus ts ON ts.txstatus_id = st.txstatus_id
                WHERE p.device_id = ?
                ORDER BY p.paid_at DESC, p.tx_payment_id DESC
                LIMIT 20
                """,
                (rs, rowNum) -> {
                    Timestamp paidAt = rs.getTimestamp("paid_at");
                    return new DevicePaymentTxDto(
                            rs.getLong("tx_payment_id"),
                            rs.getLong("tx_id"),
                            rs.getString("tx_number"),
                            rs.getString("terminal_code"),
                            rs.getString("reference_no"),
                            rs.getBigDecimal("amount"),
                            paidAt != null ? paidAt.toLocalDateTime().toString() : null,
                            rs.getString("txstatus_code")
                    );
                },
                id
        );

        return new DeviceDetailDto(
                h.deviceId(),
                h.deviceCode(),
                h.deviceName(),
                h.siteId(),
                h.siteCode(),
                h.siteName(),
                h.paymentmethodId(),
                h.paymentmethodCode(),
                h.paymentmethodName(),
                h.isActive(),
                h.totalTxCount(),
                h.totalPaymentAmount(),
                payments
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody DeviceSaveRequest req) {
        String code = req.deviceCode() != null ? req.deviceCode().trim() : "";
        String name = req.deviceName() != null ? req.deviceName().trim() : "";
        if (code.isEmpty() || name.isEmpty()) {
            return ResponseEntity.badRequest().body("Kode dan nama device wajib diisi.");
        }
        if (code.length() > 30) {
            return ResponseEntity.badRequest().body("Kode device maksimal 30 karakter.");
        }
        if (name.length() > 100) {
            return ResponseEntity.badRequest().body("Nama device maksimal 100 karakter.");
        }
        if (req.siteId() == null) {
            return ResponseEntity.badRequest().body("Cabang (Site) device wajib dipilih.");
        }
        if (req.paymentmethodId() == null) {
            return ResponseEntity.badRequest().body("Metode pembayaran (Payment Method) wajib dipilih.");
        }
        boolean active = req.isActive() == null || req.isActive();

        try {
            Integer id = req.deviceId();
            if (id != null) {
                int updated = jdbcTemplate.update("""
                        UPDATE device
                        SET device_code      = ?,
                            device_name      = ?,
                            site_id          = ?,
                            paymentmethod_id = ?,
                            is_active        = ?
                        WHERE device_id = ?
                        """, code, name, req.siteId(), req.paymentmethodId(), active, id);
                if (updated == 0) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Device ID tidak ditemukan");
                }
            } else {
                Integer nextId = jdbcTemplate.queryForObject(
                        "SELECT GREATEST(nextval('device_id_seq')::integer, COALESCE((SELECT MAX(device_id) + 1 FROM device), 1))",
                        Integer.class
                );
                id = nextId != null ? nextId : 1;
                jdbcTemplate.update("""
                        INSERT INTO device (device_id, device_code, device_name, site_id, paymentmethod_id, is_active)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """, id, code, name, req.siteId(), req.paymentmethodId(), active);
            }
            return ResponseEntity.ok(new DeviceSavedDto(id, code, name, req.siteId(), req.paymentmethodId(), active));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode device sudah digunakan atau referensi Cabang / Payment Method tidak valid.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        try {
            int deleted = jdbcTemplate.update("DELETE FROM device WHERE device_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Device tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Device tidak dapat dihapus karena sudah tercatat pada pembayaran transaksi. Silakan nonaktifkan device.");
        }
    }

    private String buildFilterSql(
            String q,
            Integer siteId,
            Short paymentmethodId,
            Boolean isActive,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append(" AND (LOWER(d.device_code) LIKE LOWER(?) OR LOWER(d.device_name) LIKE LOWER(?))");
            params.add(kw);
            params.add(kw);
        }
        if (siteId != null) {
            sql.append(" AND d.site_id = ?");
            params.add(siteId);
        }
        if (paymentmethodId != null) {
            sql.append(" AND d.paymentmethod_id = ?");
            params.add(paymentmethodId);
        }
        if (isActive != null) {
            sql.append(" AND d.is_active = ?");
            params.add(isActive);
        }
        List<Integer> allowedSiteIds = resolveAllowedSiteIds();
        if (allowedSiteIds != null && !allowedSiteIds.isEmpty()) {
            sql.append(" AND d.site_id IN (");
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

    private List<DeviceRowDto> queryRows(String sql, Object[] args) {
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new DeviceRowDto(
                        rs.getInt("device_id"),
                        rs.getString("device_code"),
                        rs.getString("device_name"),
                        rs.getInt("site_id"),
                        rs.getString("site_code"),
                        rs.getString("site_name"),
                        rs.getShort("paymentmethod_id"),
                        rs.getString("paymentmethod_code"),
                        rs.getString("paymentmethod_name"),
                        rs.getBoolean("is_active"),
                        rs.getLong("total_tx_count"),
                        rs.getBigDecimal("total_payment_amount")
                ),
                args
        );
    }

    public record DeviceRowDto(
            Integer deviceId,
            String deviceCode,
            String deviceName,
            Integer siteId,
            String siteCode,
            String siteName,
            Short paymentmethodId,
            String paymentmethodCode,
            String paymentmethodName,
            boolean isActive,
            long totalTxCount,
            BigDecimal totalPaymentAmount
    ) {}

    public record DevicePaymentTxDto(
            Long txPaymentId,
            Long txId,
            String txNumber,
            String terminalCode,
            String referenceNo,
            BigDecimal amount,
            String paidAt,
            String txstatusCode
    ) {}

    public record DeviceDetailDto(
            Integer deviceId,
            String deviceCode,
            String deviceName,
            Integer siteId,
            String siteCode,
            String siteName,
            Short paymentmethodId,
            String paymentmethodCode,
            String paymentmethodName,
            boolean isActive,
            long totalTxCount,
            BigDecimal totalPaymentAmount,
            List<DevicePaymentTxDto> recentPayments
    ) {}

    public record DeviceSavedDto(
            Integer deviceId,
            String deviceCode,
            String deviceName,
            Integer siteId,
            Short paymentmethodId,
            boolean isActive
    ) {}

    public record DeviceSaveRequest(
            Integer deviceId,
            String deviceCode,
            String deviceName,
            Integer siteId,
            Short paymentmethodId,
            Boolean isActive
    ) {}
}
