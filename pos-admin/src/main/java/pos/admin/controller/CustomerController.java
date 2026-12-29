package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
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
@RequestMapping("/api/admin/customers")
@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'CASHIER', 'MARKETING')")
public class CustomerController {

    private static final Pattern SIMPLE_EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private static final String BASE_SELECT_SQL = """
            SELECT
                c.customer_id,
                c.customer_code,
                c.customer_name,
                c.gender,
                c.phone,
                c.email,
                c.is_active,
                COALESCE(tx.tx_count, 0) AS total_tx_count,
                COALESCE(tx.sales_amount, 0) AS total_sales_amount
            FROM customer c
            LEFT JOIN (
                SELECT
                    customer_id,
                    COUNT(*) AS tx_count,
                    COALESCE(SUM(net_amount), 0) AS sales_amount
                FROM sales_tx
                WHERE txstatus_id = 1 AND customer_id IS NOT NULL
                GROUP BY customer_id
            ) tx ON tx.customer_id = c.customer_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public CustomerController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<CustomerRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, gender, isActive, params);
        return queryRows(BASE_SELECT_SQL + filterSql + " ORDER BY c.customer_id ASC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<CustomerRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, gender, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM customer c WHERE 1=1" + filterSql,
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

        List<CustomerRowDto> rows = queryRows(
                BASE_SELECT_SQL + filterSql + " ORDER BY c.customer_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    public CustomerDetailDto findById(@PathVariable Long id) {
        List<CustomerRowDto> rows = queryRows(
                BASE_SELECT_SQL + " AND c.customer_id = ?",
                new Object[]{id}
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer tidak ditemukan");
        }
        CustomerRowDto h = rows.getFirst();

        List<CustomerTxDto> txs = jdbcTemplate.query("""
                SELECT
                    st.tx_id,
                    st.tx_number,
                    s.site_code,
                    t.terminal_code,
                    st.tx_date,
                    ts.txstatus_code,
                    st.net_amount
                FROM sales_tx st
                JOIN site s ON s.site_id = st.site_id
                JOIN terminal t ON t.terminal_id = st.terminal_id
                JOIN txstatus ts ON ts.txstatus_id = st.txstatus_id
                WHERE st.customer_id = ?
                ORDER BY st.tx_date DESC, st.tx_id DESC
                LIMIT 20
                """,
                (rs, rowNum) -> {
                    Timestamp txDate = rs.getTimestamp("tx_date");
                    return new CustomerTxDto(
                            rs.getLong("tx_id"),
                            rs.getString("tx_number"),
                            rs.getString("site_code"),
                            rs.getString("terminal_code"),
                            txDate != null ? txDate.toLocalDateTime().toString() : null,
                            rs.getString("txstatus_code"),
                            rs.getBigDecimal("net_amount")
                    );
                },
                id
        );

        return new CustomerDetailDto(
                h.customerId(),
                h.customerCode(),
                h.customerName(),
                h.gender(),
                h.phone(),
                h.email(),
                h.isActive(),
                h.totalTxCount(),
                h.totalSalesAmount(),
                txs
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody CustomerSaveRequest req) {
        String code = req.customerCode() != null ? req.customerCode().trim() : "";
        String name = req.customerName() != null ? req.customerName().trim() : "";
        if (code.isEmpty() || name.isEmpty()) {
            return ResponseEntity.badRequest().body("Kode dan nama customer wajib diisi.");
        }
        if (code.length() > 30) {
            return ResponseEntity.badRequest().body("Kode customer maksimal 30 karakter.");
        }
        if (name.length() > 100) {
            return ResponseEntity.badRequest().body("Nama customer maksimal 100 karakter.");
        }

        String gender = (req.gender() != null && !req.gender().isBlank())
                ? req.gender().trim().toUpperCase()
                : null;
        if (gender != null && !gender.equals("M") && !gender.equals("F")) {
            return ResponseEntity.badRequest().body("Field gender hanya boleh berisi M atau F.");
        }

        String phone = (req.phone() != null && !req.phone().isBlank()) ? req.phone().trim() : null;
        if (phone != null && phone.length() > 30) {
            return ResponseEntity.badRequest().body("Nomor telepon maksimal 30 karakter.");
        }

        String email = (req.email() != null && !req.email().isBlank()) ? req.email().trim() : null;
        if (email != null) {
            if (email.length() > 100) {
                return ResponseEntity.badRequest().body("Email customer maksimal 100 karakter.");
            }
            if (!SIMPLE_EMAIL_PATTERN.matcher(email).matches()) {
                return ResponseEntity.badRequest().body("Format email customer tidak valid.");
            }
        }

        boolean active = req.isActive() == null || req.isActive();

        try {
            Long id = req.customerId();
            if (id != null) {
                int updated = jdbcTemplate.update("""
                        UPDATE customer
                        SET customer_code = ?,
                            customer_name = ?,
                            gender        = ?,
                            phone         = ?,
                            email         = ?,
                            is_active     = ?
                        WHERE customer_id = ?
                        """, code, name, gender, phone, email, active, id);
                if (updated == 0) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer ID tidak ditemukan");
                }
            } else {
                Long nextId = jdbcTemplate.queryForObject(
                        "SELECT GREATEST(nextval('customer_id_seq'), COALESCE((SELECT MAX(customer_id) + 1 FROM customer), 1))",
                        Long.class
                );
                id = nextId != null ? nextId : 1L;
                jdbcTemplate.update("""
                        INSERT INTO customer (
                            customer_id, customer_code, customer_name, gender, phone, email, is_active
                        ) VALUES (?, ?, ?, ?, ?, ?, ?)
                        """, id, code, name, gender, phone, email, active);
            }
            return ResponseEntity.ok(new CustomerRowDto(
                    id, code, name, gender, phone, email, active, 0L, BigDecimal.ZERO
            ));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode customer sudah digunakan.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Long id) {
        try {
            int deleted = jdbcTemplate.update("DELETE FROM customer WHERE customer_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Customer tidak dapat dihapus karena sudah tercatat pada transaksi penjualan. Silakan nonaktifkan customer.");
        }
    }

    private String buildFilterSql(String q, String gender, Boolean isActive, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append("""
                     AND (
                        LOWER(c.customer_code) LIKE LOWER(?)
                        OR LOWER(c.customer_name) LIKE LOWER(?)
                        OR LOWER(COALESCE(c.phone, '')) LIKE LOWER(?)
                        OR LOWER(COALESCE(c.email, '')) LIKE LOWER(?)
                     )
                    """);
            params.add(kw);
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }
        if (gender != null && !gender.isBlank()) {
            sql.append(" AND UPPER(c.gender) = UPPER(?)");
            params.add(gender.trim());
        }
        if (isActive != null) {
            sql.append(" AND c.is_active = ?");
            params.add(isActive);
        }
        return sql.toString();
    }

    private List<CustomerRowDto> queryRows(String sql, Object[] args) {
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new CustomerRowDto(
                        rs.getLong("customer_id"),
                        rs.getString("customer_code"),
                        rs.getString("customer_name"),
                        rs.getString("gender"),
                        rs.getString("phone"),
                        rs.getString("email"),
                        rs.getBoolean("is_active"),
                        rs.getLong("total_tx_count"),
                        rs.getBigDecimal("total_sales_amount")
                ),
                args
        );
    }

    public record CustomerRowDto(
            Long customerId,
            String customerCode,
            String customerName,
            String gender,
            String phone,
            String email,
            boolean isActive,
            long totalTxCount,
            BigDecimal totalSalesAmount
    ) {}

    public record CustomerTxDto(
            Long txId,
            String txNumber,
            String siteCode,
            String terminalCode,
            String txDate,
            String txstatusCode,
            BigDecimal netAmount
    ) {}

    public record CustomerDetailDto(
            Long customerId,
            String customerCode,
            String customerName,
            String gender,
            String phone,
            String email,
            boolean isActive,
            long totalTxCount,
            BigDecimal totalSalesAmount,
            List<CustomerTxDto> recentTransactions
    ) {}

    public record CustomerSaveRequest(
            Long customerId,
            String customerCode,
            String customerName,
            String gender,
            String phone,
            String email,
            Boolean isActive
    ) {}
}
