package pos.admin.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
@RequestMapping("/api/admin/categories")
@PreAuthorize("hasRole('ADMIN')")
public class CategoryController {

    private static final String BASE_SELECT_SQL = """
            SELECT
                c.ctg_id,
                c.ctg_code,
                c.ctg_name,
                c.ctg_descr,
                c.gro_id,
                g.gro_name,
                c.is_active,
                COALESCE(sc.sku_count, 0) AS total_skus
            FROM ctg c
            JOIN gro g ON g.gro_id = c.gro_id
            LEFT JOIN (SELECT ctg_id, COUNT(*) AS sku_count FROM sku GROUP BY ctg_id) sc ON sc.ctg_id = c.ctg_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public CategoryController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<CategoryDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer groId,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, groId, isActive, params);
        return queryRows(BASE_SELECT_SQL + filterSql + " ORDER BY c.ctg_id ASC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<CategoryDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer groId,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, groId, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ctg c JOIN gro g ON g.gro_id = c.gro_id WHERE 1=1" + filterSql,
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

        List<CategoryDto> rows = queryRows(
                BASE_SELECT_SQL + filterSql + " ORDER BY c.ctg_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    public CategoryDto findById(@PathVariable Integer id) {
        List<CategoryDto> rows = queryRows(BASE_SELECT_SQL + " AND c.ctg_id = ?", new Object[]{id});
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Category tidak ditemukan");
        }
        return rows.getFirst();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> save(@RequestBody CategorySaveRequest req) {
        Objects.requireNonNull(req);
        String code = req.ctgCode() != null ? req.ctgCode().trim().toUpperCase() : "";
        String name = req.ctgName() != null ? req.ctgName().trim() : "";
        if (code.isBlank() || name.isBlank()) {
            return ResponseEntity.badRequest().body("Kode category dan nama category wajib diisi.");
        }
        if (code.length() > 10) {
            return ResponseEntity.badRequest().body("Kode category maksimal 10 karakter.");
        }
        if (name.length() > 60) {
            return ResponseEntity.badRequest().body("Nama category maksimal 60 karakter.");
        }
        String descr = (req.ctgDescr() != null && !req.ctgDescr().isBlank()) ? req.ctgDescr().trim() : null;
        if (descr != null && descr.length() > 255) {
            return ResponseEntity.badRequest().body("Deskripsi category maksimal 255 karakter.");
        }
        if (req.groId() == null) {
            return ResponseEntity.badRequest().body("Group induk wajib dipilih.");
        }
        Long groExists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM gro WHERE gro_id = ?", Long.class, req.groId());
        if (groExists == null || groExists == 0) {
            return ResponseEntity.badRequest().body("Group induk tidak valid.");
        }
        boolean isActive = req.isActive() == null || req.isActive();

        Integer ctgId = req.ctgId();
        boolean isUpdate = ctgId != null;
        if (isUpdate) {
            Long exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ctg WHERE ctg_id = ?", Long.class, ctgId);
            if (exists == null || exists == 0) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Category tidak ditemukan.");
            }
            Long dup = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM ctg WHERE (LOWER(ctg_code) = LOWER(?) OR LOWER(ctg_name) = LOWER(?)) AND ctg_id <> ?",
                    Long.class, code, name, ctgId
            );
            if (dup != null && dup > 0) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Kode atau nama category sudah digunakan.");
            }
            jdbcTemplate.update(
                    "UPDATE ctg SET ctg_code = ?, ctg_name = ?, ctg_descr = ?, gro_id = ?, is_active = ? WHERE ctg_id = ?",
                    code, name, descr, req.groId(), isActive, ctgId
            );
            recordAuditLog("UPDATE", ctgId, code);
        } else {
            Long dup = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM ctg WHERE LOWER(ctg_code) = LOWER(?) OR LOWER(ctg_name) = LOWER(?)",
                    Long.class, code, name
            );
            if (dup != null && dup > 0) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Kode atau nama category sudah digunakan.");
            }
            Long nextId = jdbcTemplate.queryForObject(
                    "SELECT GREATEST(nextval('ctg_id_seq'), COALESCE((SELECT MAX(ctg_id) + 1 FROM ctg), 1))",
                    Long.class
            );
            ctgId = nextId != null ? nextId.intValue() : 1;
            try {
                jdbcTemplate.update(
                        "INSERT INTO ctg (ctg_id, ctg_code, ctg_name, ctg_descr, gro_id, is_active) VALUES (?, ?, ?, ?, ?, ?)",
                        ctgId, code, name, descr, req.groId(), isActive
                );
            } catch (DataIntegrityViolationException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Kode atau nama category sudah digunakan.");
            }
            recordAuditLog("CREATE", ctgId, code);
        }

        List<CategoryDto> saved = queryRows(BASE_SELECT_SQL + " AND c.ctg_id = ?", new Object[]{ctgId});
        return ResponseEntity.ok(saved.isEmpty() ? new CategoryDto(ctgId, code, name, descr, req.groId(), null, isActive, 0L) : saved.getFirst());
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        Long exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ctg WHERE ctg_id = ?", Long.class, id);
        if (exists == null || exists == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Category tidak ditemukan.");
        }
        Long skuRef = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sku WHERE ctg_id = ?", Long.class, id);
        Long promoRef = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM promoitem_target pt
                JOIN ctg c ON (c.ctg_code = pt.target_code OR CAST(c.ctg_id AS VARCHAR) = pt.target_code)
                WHERE pt.target_type = 'CATEGORY' AND c.ctg_id = ?
                """,
                Long.class, id
        );
        if ((skuRef != null && skuRef > 0) || (promoRef != null && promoRef > 0)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Category tidak dapat dihapus karena masih digunakan oleh SKU atau Promo. Silakan nonaktifkan category.");
        }
        try {
            jdbcTemplate.update("DELETE FROM ctg WHERE ctg_id = ?", id);
            recordAuditLog("DELETE", id, null);
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Category tidak dapat dihapus karena masih direferensikan.");
        }
    }

    private String buildFilterSql(String q, Integer groId, Boolean isActive, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append(" AND (LOWER(c.ctg_code) LIKE LOWER(?) OR LOWER(c.ctg_name) LIKE LOWER(?))");
            params.add(kw);
            params.add(kw);
        }
        if (groId != null) {
            sql.append(" AND c.gro_id = ?");
            params.add(groId);
        }
        if (isActive != null) {
            sql.append(" AND c.is_active = ?");
            params.add(isActive);
        }
        return sql.toString();
    }

    private List<CategoryDto> queryRows(String sql, Object[] args) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> new CategoryDto(
                rs.getInt("ctg_id"),
                rs.getString("ctg_code"),
                rs.getString("ctg_name"),
                rs.getString("ctg_descr"),
                rs.getInt("gro_id"),
                rs.getString("gro_name"),
                rs.getBoolean("is_active"),
                rs.getLong("total_skus")
        ), args);
    }

    private void recordAuditLog(String action, Integer entityId, String reason) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null) return;
        List<Long> userIds = jdbcTemplate.query(
                "SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                (rs, r) -> rs.getLong("user_id"),
                auth.getName()
        );
        if (userIds.isEmpty()) return;
        Long nextAuditId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(audit_id), 0) + 1 FROM audit_log", Long.class);
        jdbcTemplate.update(
                "INSERT INTO audit_log (audit_id, site_id, terminal_id, user_id, action, entity_name, entity_id, reason) VALUES (?, NULL, NULL, ?, ?, 'ctg', ?, ?)",
                nextAuditId != null ? nextAuditId : 1L, userIds.getFirst(), action, String.valueOf(entityId), reason
        );
    }

    public record CategoryDto(
            Integer ctgId,
            String ctgCode,
            String ctgName,
            String ctgDescr,
            Integer groId,
            String groName,
            boolean isActive,
            long totalSkus
    ) {}

    public record CategorySaveRequest(
            Integer ctgId,
            String ctgCode,
            String ctgName,
            String ctgDescr,
            Integer groId,
            Boolean isActive
    ) {}
}
