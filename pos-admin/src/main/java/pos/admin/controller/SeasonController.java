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
@RequestMapping("/api/admin/seasons")
@PreAuthorize("hasRole('ADMIN')")
public class SeasonController {

    private static final String BASE_SELECT_SQL = """
            SELECT
                s.sea_id,
                s.sea_code,
                s.sea_name,
                s.sea_year,
                s.seagroup,
                s.is_active,
                COALESCE(sc.sku_count, 0) AS total_skus
            FROM sea s
            LEFT JOIN (SELECT sea_id, COUNT(*) AS sku_count FROM sku GROUP BY sea_id) sc ON sc.sea_id = s.sea_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public SeasonController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<SeasonDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String seagroup,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, seagroup, isActive, params);
        return queryRows(BASE_SELECT_SQL + filterSql + " ORDER BY s.sea_id DESC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<SeasonDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String seagroup,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, seagroup, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sea s WHERE 1=1" + filterSql,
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

        List<SeasonDto> rows = queryRows(
                BASE_SELECT_SQL + filterSql + " ORDER BY s.sea_id DESC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    public SeasonDto findById(@PathVariable Short id) {
        List<SeasonDto> rows = queryRows(BASE_SELECT_SQL + " AND s.sea_id = ?", new Object[]{id});
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Season tidak ditemukan");
        }
        return rows.getFirst();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> save(@RequestBody SeasonSaveRequest req) {
        Objects.requireNonNull(req);
        String group = req.seagroup() != null ? req.seagroup().trim().toUpperCase() : "";
        if (!"SS".equals(group) && !"FW".equals(group)) {
            return ResponseEntity.badRequest().body("Grup musim (seagroup) harus bernilai SS atau FW.");
        }
        if (req.seaYear() == null || req.seaYear() < 2000 || req.seaYear() > 2099) {
            return ResponseEntity.badRequest().body("Tahun season (sea_year) harus berupa 4 digit (2000–2099).");
        }
        String name = req.seaName() != null ? req.seaName().trim() : "";
        if (name.isBlank()) {
            return ResponseEntity.badRequest().body("Nama season wajib diisi.");
        }
        if (name.length() > 30) {
            return ResponseEntity.badRequest().body("Nama season maksimal 30 karakter.");
        }

        int twoDigitYear = req.seaYear() % 100;
        short expectedId = (short) ((twoDigitYear * 10) + ("SS".equals(group) ? 1 : 2));
        String expectedCode = String.format("%s%02d", group, twoDigitYear);

        if (req.seaId() != null && !Objects.equals(req.seaId(), expectedId)) {
            return ResponseEntity.badRequest().body("sea_id tidak sesuai aturan 3 digit untuk tahun dan grup musim (" + expectedId + ").");
        }
        String code = (req.seaCode() != null && !req.seaCode().isBlank())
                ? req.seaCode().trim().toUpperCase()
                : expectedCode;
        if (code.length() > 4 || !code.equals(expectedCode)) {
            return ResponseEntity.badRequest().body("sea_code harus sesuai pola " + expectedCode + ".");
        }

        boolean isActive = req.isActive() == null || req.isActive();
        Long exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sea WHERE sea_id = ?", Long.class, expectedId);
        boolean rowExists = exists != null && exists > 0;

        if (Boolean.TRUE.equals(req.isEdit())) {
            if (!rowExists) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Season tidak ditemukan.");
            }
            Long dupName = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM sea WHERE LOWER(sea_name) = LOWER(?) AND sea_id <> ?",
                    Long.class, name, expectedId
            );
            if (dupName != null && dupName > 0) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Nama season sudah digunakan.");
            }
            jdbcTemplate.update(
                    "UPDATE sea SET sea_code = ?, sea_name = ?, sea_year = ?, seagroup = ?, is_active = ? WHERE sea_id = ?",
                    code, name, req.seaYear(), group, isActive, expectedId
            );
            recordAuditLog("UPDATE", expectedId, code);
        } else {
            if (rowExists) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Season ID " + expectedId + " (" + code + ") sudah terdaftar.");
            }
            Long dup = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM sea WHERE LOWER(sea_code) = LOWER(?) OR LOWER(sea_name) = LOWER(?)",
                    Long.class, code, name
            );
            if (dup != null && dup > 0) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Kode atau nama season sudah digunakan.");
            }
            try {
                jdbcTemplate.update(
                        "INSERT INTO sea (sea_id, sea_code, sea_name, sea_year, seagroup, is_active) VALUES (?, ?, ?, ?, ?, ?)",
                        expectedId, code, name, req.seaYear(), group, isActive
                );
            } catch (DataIntegrityViolationException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Season sudah terdaftar.");
            }
            recordAuditLog("CREATE", expectedId, code);
        }

        List<SeasonDto> saved = queryRows(BASE_SELECT_SQL + " AND s.sea_id = ?", new Object[]{expectedId});
        return ResponseEntity.ok(saved.isEmpty() ? new SeasonDto(expectedId, code, name, req.seaYear(), group, isActive, 0L) : saved.getFirst());
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<String> delete(@PathVariable Short id) {
        Long exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sea WHERE sea_id = ?", Long.class, id);
        if (exists == null || exists == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Season tidak ditemukan.");
        }
        Long skuRef = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sku WHERE sea_id = ?", Long.class, id);
        Long promoRef = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM promoitem_target pt
                JOIN sea s ON (s.sea_code = pt.target_code OR CAST(s.sea_id AS VARCHAR) = pt.target_code)
                WHERE pt.target_type = 'SEASON' AND s.sea_id = ?
                """,
                Long.class, id
        );
        if ((skuRef != null && skuRef > 0) || (promoRef != null && promoRef > 0)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Season tidak dapat dihapus karena masih digunakan oleh SKU atau Promo. Silakan nonaktifkan season.");
        }
        try {
            jdbcTemplate.update("DELETE FROM sea WHERE sea_id = ?", id);
            recordAuditLog("DELETE", id, null);
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Season tidak dapat dihapus karena masih direferensikan.");
        }
    }

    private String buildFilterSql(String q, String seagroup, Boolean isActive, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append(" AND (LOWER(s.sea_code) LIKE LOWER(?) OR LOWER(s.sea_name) LIKE LOWER(?) OR CAST(s.sea_id AS VARCHAR) LIKE ?)");
            params.add(kw);
            params.add(kw);
            params.add(kw);
        }
        if (seagroup != null && !seagroup.isBlank()) {
            sql.append(" AND s.seagroup = ?");
            params.add(seagroup.trim().toUpperCase());
        }
        if (isActive != null) {
            sql.append(" AND s.is_active = ?");
            params.add(isActive);
        }
        return sql.toString();
    }

    private List<SeasonDto> queryRows(String sql, Object[] args) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> new SeasonDto(
                rs.getShort("sea_id"),
                rs.getString("sea_code"),
                rs.getString("sea_name"),
                rs.getShort("sea_year"),
                rs.getString("seagroup"),
                rs.getBoolean("is_active"),
                rs.getLong("total_skus")
        ), args);
    }

    private void recordAuditLog(String action, Short entityId, String reason) {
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
                "INSERT INTO audit_log (audit_id, site_id, terminal_id, user_id, action, entity_name, entity_id, reason) VALUES (?, NULL, NULL, ?, ?, 'sea', ?, ?)",
                nextAuditId != null ? nextAuditId : 1L, userIds.getFirst(), action, String.valueOf(entityId), reason
        );
    }

    public record SeasonDto(
            Short seaId,
            String seaCode,
            String seaName,
            Short seaYear,
            String seagroup,
            boolean isActive,
            long totalSkus
    ) {}

    public record SeasonSaveRequest(
            Short seaId,
            String seaCode,
            String seaName,
            Short seaYear,
            String seagroup,
            Boolean isActive,
            Boolean isEdit
    ) {}
}
