package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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
@RequestMapping("/api/admin/salespersons")
public class SalespersonController {

    private static final String BASE_LIST_SQL = """
            SELECT
                sp.salesperson_id,
                sp.salesperson_code,
                sp.salesperson_name,
                sp.site_id,
                st.site_code,
                st.site_name,
                sp.partner_id,
                p.partner_name,
                sp.updated_at,
                sp.sync_version,
                sp.is_active,
                COALESCE(tx.tx_count, 0) AS total_tx_count,
                COALESCE(tx.sales_amount, 0) AS total_sales_amount
            FROM salesperson sp
            JOIN site st ON st.site_id = sp.site_id
            LEFT JOIN partner p ON p.partner_id = sp.partner_id
            LEFT JOIN (
                SELECT salesperson_id, COUNT(*) AS tx_count, COALESCE(SUM(net_amount), 0) AS sales_amount
                FROM sales_tx
                WHERE txstatus_id = 1 AND salesperson_id IS NOT NULL
                GROUP BY salesperson_id
            ) tx ON tx.salesperson_id = sp.salesperson_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public SalespersonController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<SalespersonRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) Boolean isActive
    ) {
        Map<Integer, List<SiteUnitInfoDto>> unitsBySite = loadUnitsBySite();
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, unitId, siteId, partnerId, isActive, params);
        return jdbcTemplate.query(
                BASE_LIST_SQL + filterSql + " ORDER BY sp.salesperson_id ASC",
                (rs, rowNum) -> mapRow(rs, unitsBySite),
                params.toArray()
        );
    }

    @GetMapping(params = "page")
    public PageResponse<SalespersonRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, unitId, siteId, partnerId, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM salesperson sp JOIN site st ON st.site_id = sp.site_id WHERE 1=1" + filterSql,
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

        Map<Integer, List<SiteUnitInfoDto>> unitsBySite = loadUnitsBySite();
        List<SalespersonRowDto> rows = jdbcTemplate.query(
                BASE_LIST_SQL + filterSql + " ORDER BY sp.salesperson_id ASC LIMIT ? OFFSET ?",
                (rs, rowNum) -> mapRow(rs, unitsBySite),
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    private String buildFilterSql(
            String q,
            Integer unitId,
            Integer siteId,
            Integer partnerId,
            Boolean isActive,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append(" AND (LOWER(sp.salesperson_code) LIKE LOWER(?) OR LOWER(sp.salesperson_name) LIKE LOWER(?))");
            params.add(kw);
            params.add(kw);
        }
        if (unitId != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM site_unit su WHERE su.site_id = sp.site_id AND su.unit_id = ?)");
            params.add(unitId);
        }
        if (siteId != null) {
            sql.append(" AND sp.site_id = ?");
            params.add(siteId);
        }
        if (partnerId != null) {
            sql.append(" AND sp.partner_id = ?");
            params.add(partnerId);
        }
        if (isActive != null) {
            sql.append(" AND sp.is_active = ?");
            params.add(isActive);
        }
        UserSalespersonScope scope = resolveUserSalespersonScope();
        if (scope.partnerId() != null) {
            sql.append(" AND sp.partner_id = ?");
            params.add(scope.partnerId());
        }
        if (scope.allowedSiteIds() != null && !scope.allowedSiteIds().isEmpty()) {
            sql.append(" AND sp.site_id IN (");
            for (int i = 0; i < scope.allowedSiteIds().size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("?");
                params.add(scope.allowedSiteIds().get(i));
            }
            sql.append(")");
        }
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty()) {
            sql.append(" AND EXISTS (SELECT 1 FROM site_unit su WHERE su.site_id = sp.site_id AND su.unit_id IN (");
            for (int i = 0; i < scope.allowedUnitIds().size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("?");
                params.add(scope.allowedUnitIds().get(i));
            }
            sql.append("))");
        }
        return sql.toString();
    }

    private record UserSalespersonScope(Integer partnerId, List<Integer> allowedUnitIds, List<Integer> allowedSiteIds) {}

    private UserSalespersonScope resolveUserSalespersonScope() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || auth.getName().isBlank()) {
            return new UserSalespersonScope(null, List.of(), List.of());
        }
        List<Integer> partnerRows = jdbcTemplate.query(
                "SELECT partner_id FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                (rs, rowNum) -> rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                auth.getName()
        );
        Integer partnerId = partnerRows.isEmpty() ? null : partnerRows.getFirst();
        List<Integer> unitIds = jdbcTemplate.query(
                """
                SELECT uu.unit_id
                FROM user_unit uu
                JOIN "user" u ON u.user_id = uu.user_id
                WHERE LOWER(u.username) = LOWER(?)
                ORDER BY uu.unit_id ASC
                """,
                (rs, rowNum) -> rs.getInt("unit_id"),
                auth.getName()
        );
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
        return new UserSalespersonScope(partnerId, unitIds, siteIds);
    }

    @GetMapping("/{id}")
    public SalespersonRowDto findById(@PathVariable Long id) {
        Map<Integer, List<SiteUnitInfoDto>> unitsBySite = loadUnitsBySite();
        List<SalespersonRowDto> rows = jdbcTemplate.query(
                BASE_LIST_SQL + " AND sp.salesperson_id = ?",
                (rs, rowNum) -> mapRow(rs, unitsBySite),
                id
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Salesperson tidak ditemukan");
        }
        return rows.get(0);
    }

    private Map<Integer, List<SiteUnitInfoDto>> loadUnitsBySite() {
        Map<Integer, List<SiteUnitInfoDto>> map = new HashMap<>();
        jdbcTemplate.query("""
                SELECT su.site_id, u.unit_id, u.unit_code, u.unit_name
                FROM site_unit su
                JOIN unit u ON u.unit_id = su.unit_id
                ORDER BY u.unit_id ASC
                """, rs -> {
            int sid = rs.getInt("site_id");
            map.computeIfAbsent(sid, k -> new ArrayList<>())
                    .add(new SiteUnitInfoDto(rs.getInt("unit_id"), rs.getString("unit_code"), rs.getString("unit_name")));
        });
        return map;
    }

    private SalespersonRowDto mapRow(java.sql.ResultSet rs, Map<Integer, List<SiteUnitInfoDto>> unitsBySite) throws java.sql.SQLException {
        Timestamp upd = rs.getTimestamp("updated_at");
        int sid = rs.getInt("site_id");
        List<SiteUnitInfoDto> units = unitsBySite.getOrDefault(sid, List.of());
        List<Integer> uIds = units.stream().map(SiteUnitInfoDto::unitId).toList();
        return new SalespersonRowDto(
                rs.getLong("salesperson_id"),
                rs.getString("salesperson_code"),
                rs.getString("salesperson_name"),
                sid,
                rs.getString("site_code"),
                rs.getString("site_name"),
                rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                rs.getString("partner_name"),
                uIds,
                units,
                upd != null ? upd.toLocalDateTime() : null,
                rs.getLong("sync_version"),
                rs.getBoolean("is_active"),
                rs.getLong("total_tx_count"),
                rs.getBigDecimal("total_sales_amount")
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> save(@RequestBody SalespersonSaveRequest req) {
        if (req.salespersonCode() == null || req.salespersonCode().isBlank()
                || req.salespersonName() == null || req.salespersonName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode dan nama salesperson wajib diisi.");
        }
        if (req.siteId() == null) {
            return ResponseEntity.badRequest().body("Cabang (Site) salesperson wajib dipilih.");
        }

        String code = req.salespersonCode().trim();
        String name = req.salespersonName().trim();
        boolean active = req.isActive() == null || req.isActive();
        Long nextSync = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM salesperson", Long.class);
        long syncVer = nextSync != null ? nextSync : 1L;

        try {
            Long id = req.salespersonId();
            if (id != null) {
                int updated = jdbcTemplate.update("""
                        UPDATE salesperson
                        SET salesperson_code = ?,
                            salesperson_name = ?,
                            site_id          = ?,
                            partner_id       = ?,
                            is_active        = ?,
                            updated_at       = CURRENT_TIMESTAMP,
                            sync_version     = ?
                        WHERE salesperson_id = ?
                        """, code, name, req.siteId(), req.partnerId(), active, syncVer, id);
                if (updated == 0) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Salesperson ID tidak ditemukan");
                }
            } else {
                Long nextId = jdbcTemplate.queryForObject(
                        "SELECT GREATEST(nextval('salesperson_id_seq'), COALESCE((SELECT MAX(salesperson_id) + 1 FROM salesperson), 1))",
                        Long.class
                );
                id = nextId != null ? nextId : 1L;
                jdbcTemplate.update("""
                        INSERT INTO salesperson (
                            salesperson_id, salesperson_code, salesperson_name, site_id, partner_id, is_active, updated_at, sync_version
                        ) VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?)
                        """, id, code, name, req.siteId(), req.partnerId(), active, syncVer);
            }
            return ResponseEntity.ok(new SalespersonSavedDto(id, code, name, req.siteId(), req.partnerId(), active, syncVer));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode salesperson sudah digunakan atau referensi Cabang/Partner tidak valid.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Long id) {
        try {
            int deleted = jdbcTemplate.update("DELETE FROM salesperson WHERE salesperson_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Salesperson tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Salesperson tidak dapat dihapus karena sudah tercatat pada transaksi penjualan. Silakan nonaktifkan salesperson.");
        }
    }

    public record SiteUnitInfoDto(Integer unitId, String unitCode, String unitName) {}

    public record SalespersonRowDto(
            Long salespersonId,
            String salespersonCode,
            String salespersonName,
            Integer siteId,
            String siteCode,
            String siteName,
            Integer partnerId,
            String partnerName,
            List<Integer> unitIds,
            List<SiteUnitInfoDto> units,
            LocalDateTime updatedAt,
            Long syncVersion,
            boolean isActive,
            long totalTxCount,
            BigDecimal totalSalesAmount
    ) {}

    public record SalespersonSavedDto(
            Long salespersonId,
            String salespersonCode,
            String salespersonName,
            Integer siteId,
            Integer partnerId,
            boolean isActive,
            Long syncVersion
    ) {}

    public record SalespersonSaveRequest(
            Long salespersonId,
            String salespersonCode,
            String salespersonName,
            Integer siteId,
            Integer partnerId,
            Boolean isActive
    ) {}
}
