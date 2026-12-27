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
@RequestMapping("/api/admin/groups")
@PreAuthorize("hasRole('ADMIN')")
public class GroupController {

    private static final String BASE_SELECT_SQL = """
            SELECT
                g.gro_id,
                g.gro_name,
                g.gro_descr,
                COALESCE(cc.ctg_count, 0) AS total_categories,
                COALESCE(sc.sku_count, 0) AS total_skus
            FROM gro g
            LEFT JOIN (SELECT gro_id, COUNT(*) AS ctg_count FROM ctg GROUP BY gro_id) cc ON cc.gro_id = g.gro_id
            LEFT JOIN (SELECT gro_id, COUNT(*) AS sku_count FROM sku GROUP BY gro_id) sc ON sc.gro_id = g.gro_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public GroupController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<GroupDto> findAll(@RequestParam(required = false) String q) {
        List<Object> params = new ArrayList<>();
        String where = buildWhere(q, params);
        return queryRows(BASE_SELECT_SQL + where + " ORDER BY g.gro_id ASC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<GroupDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String where = buildWhere(q, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM gro g" + where,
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

        List<GroupDto> rows = queryRows(
                BASE_SELECT_SQL + where + " ORDER BY g.gro_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    public GroupDetailDto findById(@PathVariable Integer id) {
        List<GroupDto> headers = queryRows(BASE_SELECT_SQL + " WHERE g.gro_id = ?", new Object[]{id});
        if (headers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Group tidak ditemukan");
        }
        GroupDto h = headers.getFirst();
        List<GroupCategoryDto> categories = jdbcTemplate.query("""
                SELECT c.ctg_id, c.ctg_code, c.ctg_name, c.is_active, COALESCE(sc.sku_count, 0) AS total_skus
                FROM ctg c
                LEFT JOIN (SELECT ctg_id, COUNT(*) AS sku_count FROM sku GROUP BY ctg_id) sc ON sc.ctg_id = c.ctg_id
                WHERE c.gro_id = ?
                ORDER BY c.ctg_id ASC
                """,
                (rs, r) -> new GroupCategoryDto(
                        rs.getInt("ctg_id"),
                        rs.getString("ctg_code"),
                        rs.getString("ctg_name"),
                        rs.getBoolean("is_active"),
                        rs.getLong("total_skus")
                ),
                id
        );
        return new GroupDetailDto(h.groId(), h.groName(), h.groDescr(), h.totalCategories(), h.totalSkus(), categories);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> save(@RequestBody GroupSaveRequest req) {
        Objects.requireNonNull(req);
        String name = req.groName() != null ? req.groName().trim() : "";
        if (name.isBlank()) {
            return ResponseEntity.badRequest().body("Nama group wajib diisi.");
        }
        if (name.length() > 60) {
            return ResponseEntity.badRequest().body("Nama group maksimal 60 karakter.");
        }
        String descr = (req.groDescr() != null && !req.groDescr().isBlank()) ? req.groDescr().trim() : null;
        if (descr != null && descr.length() > 255) {
            return ResponseEntity.badRequest().body("Deskripsi group maksimal 255 karakter.");
        }

        boolean isUpdate = req.groId() != null;
        Integer groId = req.groId();
        if (isUpdate) {
            Long exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM gro WHERE gro_id = ?", Long.class, groId);
            if (exists == null || exists == 0) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Group tidak ditemukan.");
            }
            Long dup = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM gro WHERE LOWER(gro_name) = LOWER(?) AND gro_id <> ?",
                    Long.class, name, groId
            );
            if (dup != null && dup > 0) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Nama group sudah digunakan.");
            }
            jdbcTemplate.update("UPDATE gro SET gro_name = ?, gro_descr = ? WHERE gro_id = ?", name, descr, groId);
            recordAuditLog("UPDATE", groId, name);
        } else {
            Long dup = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM gro WHERE LOWER(gro_name) = LOWER(?)",
                    Long.class, name
            );
            if (dup != null && dup > 0) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Nama group sudah digunakan.");
            }
            Long nextId = jdbcTemplate.queryForObject(
                    "SELECT GREATEST(nextval('gro_id_seq'), COALESCE((SELECT MAX(gro_id) + 1 FROM gro), 1))",
                    Long.class
            );
            groId = nextId != null ? nextId.intValue() : 1;
            try {
                jdbcTemplate.update("INSERT INTO gro (gro_id, gro_name, gro_descr) VALUES (?, ?, ?)", groId, name, descr);
            } catch (DataIntegrityViolationException ex) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body("Nama group sudah digunakan.");
            }
            recordAuditLog("CREATE", groId, name);
        }

        List<GroupDto> saved = queryRows(BASE_SELECT_SQL + " WHERE g.gro_id = ?", new Object[]{groId});
        return ResponseEntity.ok(saved.isEmpty() ? new GroupDto(groId, name, descr, 0L, 0L) : saved.getFirst());
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        Long exists = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM gro WHERE gro_id = ?", Long.class, id);
        if (exists == null || exists == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Group tidak ditemukan.");
        }
        Long ctgRef = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ctg WHERE gro_id = ?", Long.class, id);
        Long skuRef = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sku WHERE gro_id = ?", Long.class, id);
        Long promoRef = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM promoitem_target pt
                JOIN gro g ON (g.gro_name = pt.target_code OR CAST(g.gro_id AS VARCHAR) = pt.target_code)
                WHERE pt.target_type = 'GROUP' AND g.gro_id = ?
                """,
                Long.class, id
        );
        if ((ctgRef != null && ctgRef > 0) || (skuRef != null && skuRef > 0) || (promoRef != null && promoRef > 0)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Group tidak dapat dihapus karena masih memiliki Category, SKU, atau digunakan pada Promo.");
        }
        try {
            jdbcTemplate.update("DELETE FROM gro WHERE gro_id = ?", id);
            recordAuditLog("DELETE", id, null);
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Group tidak dapat dihapus karena masih direferensikan.");
        }
    }

    private String buildWhere(String q, List<Object> params) {
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            params.add(kw);
            params.add(kw);
            return " WHERE (LOWER(g.gro_name) LIKE LOWER(?) OR LOWER(COALESCE(g.gro_descr, '')) LIKE LOWER(?))";
        }
        return "";
    }

    private List<GroupDto> queryRows(String sql, Object[] args) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> new GroupDto(
                rs.getInt("gro_id"),
                rs.getString("gro_name"),
                rs.getString("gro_descr"),
                rs.getLong("total_categories"),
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
                "INSERT INTO audit_log (audit_id, site_id, terminal_id, user_id, action, entity_name, entity_id, reason) VALUES (?, NULL, NULL, ?, ?, 'gro', ?, ?)",
                nextAuditId != null ? nextAuditId : 1L, userIds.getFirst(), action, String.valueOf(entityId), reason
        );
    }

    public record GroupDto(Integer groId, String groName, String groDescr, long totalCategories, long totalSkus) {}

    public record GroupCategoryDto(Integer ctgId, String ctgCode, String ctgName, boolean isActive, long totalSkus) {}

    public record GroupDetailDto(
            Integer groId,
            String groName,
            String groDescr,
            long totalCategories,
            long totalSkus,
            List<GroupCategoryDto> categories
    ) {}

    public record GroupSaveRequest(Integer groId, String groName, String groDescr) {}
}
