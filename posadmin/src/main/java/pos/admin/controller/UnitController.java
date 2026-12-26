package pos.admin.controller;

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
@RequestMapping("/api/admin/units")
public class UnitController {

    private final JdbcTemplate jdbcTemplate;

    public UnitController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final String UNIT_LIST_SQL = """
            SELECT
                u.unit_id,
                u.unit_code,
                u.unit_name,
                u.description,
                u.is_active,
                u.sync_version,
                COALESCE(bc.brand_count, 0) AS total_brands,
                COALESCE(sc.site_count, 0) AS total_sites,
                COALESCE(uc.user_count, 0) AS total_users
            FROM unit u
            LEFT JOIN (SELECT unit_id, COUNT(*) AS brand_count FROM brand GROUP BY unit_id) bc ON bc.unit_id = u.unit_id
            LEFT JOIN (SELECT unit_id, COUNT(*) AS site_count FROM site_unit GROUP BY unit_id) sc ON sc.unit_id = u.unit_id
            LEFT JOIN (SELECT unit_id, COUNT(*) AS user_count FROM user_unit GROUP BY unit_id) uc ON uc.unit_id = u.unit_id
            ORDER BY u.unit_id ASC
            """;

    @GetMapping
    public List<UnitDto> findAll() {
        return jdbcTemplate.query(UNIT_LIST_SQL, this::mapUnitDto);
    }

    @GetMapping(params = "page")
    public PageResponse<UnitDto> findPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        Long countRes = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM unit", Long.class);
        long totalElements = countRes != null ? countRes : 0L;
        int totalPages = PageResponse.calcTotalPages(totalElements, safeSize);
        int safePage = PageResponse.clampPage(page, totalPages);
        long offset = (long) safePage * safeSize;

        List<UnitDto> rows = jdbcTemplate.query(
                UNIT_LIST_SQL + " LIMIT ? OFFSET ?",
                this::mapUnitDto,
                safeSize, offset
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    private UnitDto mapUnitDto(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new UnitDto(
                rs.getInt("unit_id"),
                rs.getString("unit_code"),
                rs.getString("unit_name"),
                rs.getString("description"),
                rs.getBoolean("is_active"),
                rs.getLong("sync_version"),
                rs.getLong("total_brands"),
                rs.getLong("total_sites"),
                rs.getLong("total_users")
        );
    }

    @GetMapping("/{id}")
    public UnitDetailDto findById(@PathVariable Integer id) {
        List<UnitHeaderRow> rows = jdbcTemplate.query("""
                SELECT
                    u.unit_id,
                    u.unit_code,
                    u.unit_name,
                    u.description,
                    u.is_active,
                    u.updated_at,
                    u.sync_version,
                    (SELECT COUNT(*) FROM brand b WHERE b.unit_id = u.unit_id) AS total_brands,
                    (SELECT COUNT(*) FROM site_unit su WHERE su.unit_id = u.unit_id) AS total_sites,
                    (SELECT COUNT(*) FROM user_unit uu WHERE uu.unit_id = u.unit_id) AS total_users,
                    (SELECT COUNT(*) FROM promoitem p WHERE p.unit_id = u.unit_id) AS total_promos
                FROM unit u
                WHERE u.unit_id = ?
                """, (rs, rowNum) -> {
            Timestamp upd = rs.getTimestamp("updated_at");
            return new UnitHeaderRow(
                    rs.getInt("unit_id"),
                    rs.getString("unit_code"),
                    rs.getString("unit_name"),
                    rs.getString("description"),
                    rs.getBoolean("is_active"),
                    upd != null ? upd.toLocalDateTime() : null,
                    rs.getLong("sync_version"),
                    rs.getLong("total_brands"),
                    rs.getLong("total_sites"),
                    rs.getLong("total_users"),
                    rs.getLong("total_promos")
            );
        }, id);

        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unit tidak ditemukan");
        }
        UnitHeaderRow header = rows.getFirst();

        List<UnitBrandDto> brands = jdbcTemplate.query("""
                SELECT
                    b.brand_id,
                    b.brand_code,
                    b.brand_name,
                    b.is_active,
                    COALESCE(sk.sku_count, 0) AS total_skus
                FROM brand b
                LEFT JOIN (SELECT brand_id, COUNT(*) AS sku_count FROM sku GROUP BY brand_id) sk ON sk.brand_id = b.brand_id
                WHERE b.unit_id = ?
                ORDER BY b.brand_id ASC
                """, (rs, rowNum) -> new UnitBrandDto(
                rs.getInt("brand_id"),
                rs.getString("brand_code"),
                rs.getString("brand_name"),
                rs.getBoolean("is_active"),
                rs.getLong("total_skus")
        ), id);

        List<String> allBrandCodes = brands.stream().map(UnitBrandDto::brandCode).toList();

        Map<Integer, List<String>> explicitSiteBrands = new HashMap<>();
        jdbcTemplate.query("""
                SELECT sb.site_id, b.brand_code
                FROM site_brand sb
                JOIN brand b ON b.brand_id = sb.brand_id
                JOIN site_unit su ON su.site_id = sb.site_id AND su.unit_id = b.unit_id
                WHERE b.unit_id = ?
                ORDER BY sb.site_id ASC, b.brand_id ASC
                """, rs -> {
            int siteId = rs.getInt("site_id");
            explicitSiteBrands.computeIfAbsent(siteId, k -> new ArrayList<>()).add(rs.getString("brand_code"));
        }, id);

        List<UnitRelatedSiteDto> sites = jdbcTemplate.query("""
                SELECT
                    s.site_id,
                    s.site_code,
                    s.site_name,
                    s.is_active,
                    COALESCE(tc.term_count, 0) AS terminal_count,
                    NOT EXISTS (SELECT 1 FROM site_brand sb0 WHERE sb0.site_id = s.site_id) AS all_unit_brands
                FROM site_unit su
                JOIN site s ON s.site_id = su.site_id
                LEFT JOIN (SELECT site_id, COUNT(*) AS term_count FROM terminal GROUP BY site_id) tc ON tc.site_id = s.site_id
                WHERE su.unit_id = ?
                ORDER BY s.site_id ASC
                """, (rs, rowNum) -> {
            int siteId = rs.getInt("site_id");
            boolean allUnitBrands = rs.getBoolean("all_unit_brands");
            List<String> unitBrandsInSite = allUnitBrands
                    ? allBrandCodes
                    : explicitSiteBrands.getOrDefault(siteId, List.of());
            return new UnitRelatedSiteDto(
                    siteId,
                    rs.getString("site_code"),
                    rs.getString("site_name"),
                    rs.getBoolean("is_active"),
                    rs.getLong("terminal_count"),
                    allUnitBrands,
                    unitBrandsInSite
            );
        }, id);

        return new UnitDetailDto(
                header.unitId(),
                header.unitCode(),
                header.unitName(),
                header.description(),
                header.isActive(),
                header.updatedAt(),
                header.syncVersion(),
                header.totalBrands(),
                header.totalSites(),
                header.totalUsers(),
                header.totalPromos(),
                sites,
                brands
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> save(@RequestBody UnitRequest req) {
        if (req.unitCode() == null || req.unitCode().isBlank()
                || req.unitName() == null || req.unitName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode unit dan nama unit wajib diisi.");
        }
        String code = req.unitCode().trim();
        String name = req.unitName().trim();
        if (name.length() > 90) {
            return ResponseEntity.badRequest().body("Nama unit maksimal 90 karakter.");
        }
        String desc = (req.description() != null && !req.description().isBlank()) ? req.description().trim() : null;
        Integer id = req.unitId();
        if (id == null) {
            id = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(unit_id), 0) + 1 FROM unit", Integer.class);
        }
        boolean active = req.isActive() == null || req.isActive();
        Long nextSync = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM unit", Long.class);
        long syncVer = nextSync != null ? nextSync : 1L;

        try {
            jdbcTemplate.update("""
                    INSERT INTO unit (unit_id, unit_code, unit_name, description, is_active, updated_at, sync_version)
                    VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?)
                    ON CONFLICT (unit_id) DO UPDATE
                    SET unit_code    = EXCLUDED.unit_code,
                        unit_name    = EXCLUDED.unit_name,
                        description  = EXCLUDED.description,
                        is_active    = EXCLUDED.is_active,
                        updated_at   = CURRENT_TIMESTAMP,
                        sync_version = EXCLUDED.sync_version
                    """, id, code, name, desc, active, syncVer);
            return ResponseEntity.ok(new UnitDto(id, code, name, desc, active, syncVer, 0L, 0L, 0L));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Kode unit sudah digunakan.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        try {
            int deleted = jdbcTemplate.update("DELETE FROM unit WHERE unit_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unit tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Unit tidak dapat dihapus karena masih direferensikan oleh Brand, Cabang (Site), atau Promo.");
        }
    }

    record UnitHeaderRow(
            Integer unitId,
            String unitCode,
            String unitName,
            String description,
            boolean isActive,
            LocalDateTime updatedAt,
            Long syncVersion,
            long totalBrands,
            long totalSites,
            long totalUsers,
            long totalPromos
    ) {}

    public record UnitDto(
            Integer unitId,
            String unitCode,
            String unitName,
            String description,
            boolean isActive,
            Long syncVersion,
            long totalBrands,
            long totalSites,
            long totalUsers
    ) {}

    public record UnitRelatedSiteDto(
            Integer siteId,
            String siteCode,
            String siteName,
            boolean isActive,
            long terminalCount,
            boolean allUnitBrands,
            List<String> unitBrandsInSite
    ) {}

    public record UnitBrandDto(
            Integer brandId,
            String brandCode,
            String brandName,
            boolean isActive,
            long totalSkus
    ) {}

    public record UnitDetailDto(
            Integer unitId,
            String unitCode,
            String unitName,
            String description,
            boolean isActive,
            LocalDateTime updatedAt,
            Long syncVersion,
            long totalBrands,
            long totalSites,
            long totalUsers,
            long totalPromos,
            List<UnitRelatedSiteDto> sites,
            List<UnitBrandDto> brands
    ) {}

    public record UnitRequest(
            Integer unitId,
            String unitCode,
            String unitName,
            String description,
            Boolean isActive
    ) {}
}
