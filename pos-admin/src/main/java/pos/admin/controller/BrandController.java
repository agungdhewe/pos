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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/brands")
public class BrandController {

    private final JdbcTemplate jdbcTemplate;

    public BrandController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final String SELECT_BRAND_COLS = """
            SELECT
                b.brand_id,
                b.brand_code,
                b.brand_name,
                b.unit_id,
                u.unit_code,
                u.unit_name,
                b.is_consignment,
                b.partner_id,
                prt.partner_name,
                b.is_active,
                COALESCE(sk.sku_count, 0) AS total_skus,
                (
                    SELECT COUNT(*)
                    FROM site s
                    WHERE (
                        (EXISTS (SELECT 1 FROM site_brand sb0 WHERE sb0.site_id = s.site_id)
                         AND EXISTS (SELECT 1 FROM site_brand sb WHERE sb.site_id = s.site_id AND sb.brand_id = b.brand_id)
                         AND EXISTS (SELECT 1 FROM site_unit su WHERE su.site_id = s.site_id AND su.unit_id = b.unit_id))
                        OR
                        (NOT EXISTS (SELECT 1 FROM site_brand sb0 WHERE sb0.site_id = s.site_id)
                         AND EXISTS (SELECT 1 FROM site_unit su WHERE su.site_id = s.site_id AND su.unit_id = b.unit_id))
                    )
                ) AS total_sites
            """;

    @GetMapping
    public List<BrandDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Boolean isConsignment,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String whereClause = buildFilterClause(q, code, name, unitId, isConsignment, partnerId, isActive, params);
        String sql = SELECT_BRAND_COLS
                + " FROM brand b JOIN unit u ON u.unit_id = b.unit_id"
                + " LEFT JOIN partner prt ON prt.partner_id = b.partner_id"
                + " LEFT JOIN (SELECT brand_id, COUNT(*) AS sku_count FROM sku GROUP BY brand_id) sk ON sk.brand_id = b.brand_id"
                + whereClause
                + " ORDER BY b.brand_id ASC";
        return queryBrandRows(sql, params.toArray());
    }

    @GetMapping(params = "page")
    public BrandPageDto findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Boolean isConsignment,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = Math.clamp(size, 1, 200);
        int requestedPage = Math.max(page, 0);

        List<Object> filterParams = new ArrayList<>();
        String whereClause = buildFilterClause(q, code, name, unitId, isConsignment, partnerId, isActive, filterParams);

        Long countResult = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM brand b JOIN unit u ON u.unit_id = b.unit_id LEFT JOIN partner prt ON prt.partner_id = b.partner_id" + whereClause,
                Long.class,
                filterParams.toArray()
        );
        long totalElements = countResult != null ? countResult : 0L;
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int safePage = (totalPages > 0 && requestedPage >= totalPages) ? (totalPages - 1) : requestedPage;
        long offset = (long) safePage * safeSize;

        List<Object> dataParams = new ArrayList<>(filterParams);
        dataParams.add(safeSize);
        dataParams.add(offset);

        String dataSql = SELECT_BRAND_COLS
                + " FROM brand b JOIN unit u ON u.unit_id = b.unit_id"
                + " LEFT JOIN partner prt ON prt.partner_id = b.partner_id"
                + " LEFT JOIN (SELECT brand_id, COUNT(*) AS sku_count FROM sku GROUP BY brand_id) sk ON sk.brand_id = b.brand_id"
                + whereClause
                + " ORDER BY b.brand_id ASC LIMIT ? OFFSET ?";

        List<BrandDto> rows = queryBrandRows(dataSql, dataParams.toArray());
        return new BrandPageDto(rows, safePage, safeSize, totalElements, totalPages);
    }

    private String buildFilterClause(
            String q,
            String code,
            String name,
            Integer unitId,
            Boolean isConsignment,
            Integer partnerId,
            Boolean isActive,
            List<Object> params
    ) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            where.append(" AND (LOWER(b.brand_code) LIKE LOWER(?) OR LOWER(b.brand_name) LIKE LOWER(?))");
            params.add(kw);
            params.add(kw);
        }
        if (code != null && !code.isBlank()) {
            where.append(" AND LOWER(b.brand_code) LIKE LOWER(?)");
            params.add("%" + code.trim() + "%");
        }
        if (name != null && !name.isBlank()) {
            where.append(" AND LOWER(b.brand_name) LIKE LOWER(?)");
            params.add("%" + name.trim() + "%");
        }
        if (unitId != null) {
            where.append(" AND b.unit_id = ?");
            params.add(unitId);
        }
        if (isConsignment != null) {
            where.append(" AND b.is_consignment = ?");
            params.add(isConsignment);
        }
        if (partnerId != null) {
            where.append(" AND b.partner_id = ?");
            params.add(partnerId);
        }
        if (isActive != null) {
            where.append(" AND b.is_active = ?");
            params.add(isActive);
        }
        UserBrandScope scope = resolveUserBrandScope();
        if (scope.partnerId() != null) {
            where.append(" AND b.partner_id = ?");
            params.add(scope.partnerId());
        }
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty()) {
            where.append(" AND b.unit_id IN (");
            for (int i = 0; i < scope.allowedUnitIds().size(); i++) {
                if (i > 0) where.append(", ");
                where.append("?");
                params.add(scope.allowedUnitIds().get(i));
            }
            where.append(")");
        }
        return where.toString();
    }

    private record UserBrandScope(Integer partnerId, List<Integer> allowedUnitIds) {}

    private UserBrandScope resolveUserBrandScope() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || auth.getName().isBlank()) {
            return new UserBrandScope(null, List.of());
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
        return new UserBrandScope(partnerId, unitIds);
    }

    private List<BrandDto> queryBrandRows(String sql, Object[] args) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> new BrandDto(
                rs.getInt("brand_id"),
                rs.getString("brand_code"),
                rs.getString("brand_name"),
                rs.getInt("unit_id"),
                rs.getString("unit_code"),
                rs.getString("unit_name"),
                rs.getBoolean("is_consignment"),
                rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                rs.getString("partner_name"),
                rs.getBoolean("is_active"),
                rs.getLong("total_skus"),
                rs.getLong("total_sites")
        ), args);
    }

    @GetMapping("/{id}")
    public BrandDetailDto findById(@PathVariable Integer id) {
        List<BrandHeaderRow> headers = jdbcTemplate.query("""
                SELECT
                    b.brand_id,
                    b.brand_code,
                    b.brand_name,
                    b.unit_id,
                    u.unit_code,
                    u.unit_name,
                    u.is_active AS unit_is_active,
                    b.is_consignment,
                    b.partner_id,
                    prt.partner_name,
                    b.is_active,
                    (SELECT COUNT(*) FROM sku s WHERE s.brand_id = b.brand_id) AS total_skus,
                    (SELECT COUNT(*) FROM sku s WHERE s.brand_id = b.brand_id AND NOT s.sku_isdisabled) AS active_skus,
                    (SELECT COUNT(*) FROM promoitem p
                     WHERE EXISTS (
                         SELECT 1 FROM promoitem_target pt
                         WHERE pt.promoitem_id = p.promoitem_id
                           AND pt.target_type = 'BRAND'
                           AND (UPPER(pt.target_code) = UPPER(b.brand_code) OR pt.target_code = CAST(b.brand_id AS VARCHAR))
                     )
                        OR (NOT EXISTS (
                         SELECT 1 FROM promoitem_target pt0
                         WHERE pt0.promoitem_id = p.promoitem_id AND pt0.target_type = 'BRAND'
                     )
                            AND (p.unit_id = b.unit_id OR p.unit_id IS NULL)
                            AND (p.partner_id IS NULL OR p.partner_id = b.partner_id))
                    ) AS total_promos
                FROM brand b
                JOIN unit u ON u.unit_id = b.unit_id
                LEFT JOIN partner prt ON prt.partner_id = b.partner_id
                WHERE b.brand_id = ?
                """, (rs, rowNum) -> new BrandHeaderRow(
                rs.getInt("brand_id"),
                rs.getString("brand_code"),
                rs.getString("brand_name"),
                rs.getInt("unit_id"),
                rs.getString("unit_code"),
                rs.getString("unit_name"),
                rs.getBoolean("unit_is_active"),
                rs.getBoolean("is_consignment"),
                rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                rs.getString("partner_name"),
                rs.getBoolean("is_active"),
                rs.getLong("total_skus"),
                rs.getLong("active_skus"),
                rs.getLong("total_promos")
        ), id);

        if (headers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand tidak ditemukan");
        }
        BrandHeaderRow h = headers.getFirst();
        UserBrandScope scope = resolveUserBrandScope();
        if (scope.partnerId() != null && !Objects.equals(scope.partnerId(), h.partnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke brand partner ini.");
        }
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty() && !scope.allowedUnitIds().contains(h.unitId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke brand unit ini.");
        }

        List<BrandSiteDto> sites = jdbcTemplate.query("""
                SELECT
                    s.site_id,
                    s.site_code,
                    s.site_name,
                    s.is_active,
                    COALESCE(tc.term_count, 0) AS terminal_count,
                    NOT EXISTS (SELECT 1 FROM site_brand sb0 WHERE sb0.site_id = s.site_id) AS all_unit_brands
                FROM site s
                LEFT JOIN (SELECT site_id, COUNT(*) AS term_count FROM terminal GROUP BY site_id) tc ON tc.site_id = s.site_id
                WHERE (
                    (EXISTS (SELECT 1 FROM site_brand sb0 WHERE sb0.site_id = s.site_id)
                     AND EXISTS (SELECT 1 FROM site_brand sb WHERE sb.site_id = s.site_id AND sb.brand_id = ?)
                     AND EXISTS (SELECT 1 FROM site_unit su WHERE su.site_id = s.site_id AND su.unit_id = ?))
                    OR
                    (NOT EXISTS (SELECT 1 FROM site_brand sb0 WHERE sb0.site_id = s.site_id)
                     AND EXISTS (SELECT 1 FROM site_unit su WHERE su.site_id = s.site_id AND su.unit_id = ?))
                )
                ORDER BY s.site_id ASC
                """, (rs, rowNum) -> new BrandSiteDto(
                rs.getInt("site_id"),
                rs.getString("site_code"),
                rs.getString("site_name"),
                rs.getBoolean("is_active"),
                rs.getLong("terminal_count"),
                rs.getBoolean("all_unit_brands")
        ), h.brandId(), h.unitId(), h.unitId());

        return new BrandDetailDto(
                h.brandId(),
                h.brandCode(),
                h.brandName(),
                h.unitId(),
                h.unitCode(),
                h.unitName(),
                h.unitIsActive(),
                h.isConsignment(),
                h.partnerId(),
                h.partnerName(),
                h.isActive(),
                h.totalSkus(),
                h.activeSkus(),
                sites.size(),
                h.totalPromos(),
                sites
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> save(@RequestBody BrandRequest req) {
        if (req.brandCode() == null || req.brandCode().isBlank()
                || req.brandName() == null || req.brandName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode dan nama brand wajib diisi.");
        }
        String code = req.brandCode().trim();
        String name = req.brandName().trim();
        if (code.length() > 30) {
            return ResponseEntity.badRequest().body("Kode brand maksimal 30 karakter.");
        }
        if (name.length() > 100) {
            return ResponseEntity.badRequest().body("Nama brand maksimal 100 karakter.");
        }
        if (req.unitId() == null) {
            return ResponseEntity.badRequest().body("Setiap brand wajib mereferensi ke 1 Unit.");
        }
        boolean consignment = Boolean.TRUE.equals(req.isConsignment());
        if (consignment && req.partnerId() == null) {
            return ResponseEntity.badRequest().body("Partner wajib dipilih apabila Brand berstatus Consignment.");
        }
        if (!consignment && req.partnerId() != null) {
            return ResponseEntity.badRequest().body("Partner tidak boleh diisi apabila Brand bukan Consignment.");
        }

        Integer id = req.brandId();
        if (id != null) {
            List<Integer> existingUnits = jdbcTemplate.query(
                    "SELECT unit_id FROM brand WHERE brand_id = ?",
                    (rs, r) -> rs.getInt("unit_id"),
                    id
            );
            if (existingUnits.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand ID tidak ditemukan");
            }
            Integer oldUnitId = existingUnits.getFirst();
            if (!Objects.equals(oldUnitId, req.unitId())) {
                Long promoRef = jdbcTemplate.queryForObject("""
                        SELECT COUNT(*)
                        FROM promoitem_target pt
                        JOIN promoitem p ON p.promoitem_id = pt.promoitem_id
                        JOIN brand br ON br.brand_id = ?
                        WHERE pt.target_type = 'BRAND'
                          AND (UPPER(pt.target_code) = UPPER(br.brand_code) OR pt.target_code = CAST(br.brand_id AS VARCHAR))
                          AND p.unit_id IS NOT NULL AND p.unit_id <> ?
                        """,
                        Long.class, id, req.unitId()
                );
                if (promoRef != null && promoRef > 0) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body("Unit brand tidak dapat diubah karena Brand masih direferensikan oleh Promo pada Unit sebelumnya.");
                }
                Long invalidSiteRef = jdbcTemplate.queryForObject("""
                        SELECT COUNT(*)
                        FROM site_brand sb
                        WHERE sb.brand_id = ?
                          AND NOT EXISTS (
                              SELECT 1 FROM site_unit su
                              WHERE su.site_id = sb.site_id AND su.unit_id = ?
                          )
                        """, Long.class, id, req.unitId());
                if (invalidSiteRef != null && invalidSiteRef > 0) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body("Unit brand tidak dapat diubah karena Brand masih dipilih spesifik pada Site yang tidak memiliki Unit baru tersebut.");
                }
            }
        } else {
            id = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(brand_id), 100) + 1 FROM brand", Integer.class);
        }

        boolean active = req.isActive() == null || req.isActive();
        try {
            jdbcTemplate.update("""
                    INSERT INTO brand (brand_id, brand_code, brand_name, unit_id, is_consignment, partner_id, is_active)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT (brand_id) DO UPDATE
                    SET brand_code     = EXCLUDED.brand_code,
                        brand_name     = EXCLUDED.brand_name,
                        unit_id        = EXCLUDED.unit_id,
                        is_consignment = EXCLUDED.is_consignment,
                        partner_id     = EXCLUDED.partner_id,
                        is_active      = EXCLUDED.is_active
                    """,
                    id, code, name, req.unitId(), consignment, req.partnerId(), active
            );
            return ResponseEntity.ok(new BrandDto(id, code, name, req.unitId(), null, null, consignment, req.partnerId(), null, active, 0L, 0L));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Kode brand sudah digunakan atau referensi Unit/Partner tidak valid.");
        }
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public BrandDto update(@PathVariable Integer id, @RequestBody BrandRequest req) {
        if (req.unitId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unit wajib dipilih");
        }
        boolean consignment = Boolean.TRUE.equals(req.isConsignment());
        if (consignment && req.partnerId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Partner wajib dipilih apabila Brand berstatus Consignment");
        }
        if (!consignment && req.partnerId() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Partner tidak boleh diisi apabila Brand bukan Consignment");
        }
        boolean active = req.isActive() == null || req.isActive();
        int updated = jdbcTemplate.update(
                "UPDATE brand SET brand_code = ?, brand_name = ?, unit_id = ?, is_consignment = ?, partner_id = ?, is_active = ? WHERE brand_id = ?",
                req.brandCode(), req.brandName(), req.unitId(), consignment, req.partnerId(), active, id
        );
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand not found");
        }
        return new BrandDto(id, req.brandCode(), req.brandName(), req.unitId(), null, null, consignment, req.partnerId(), null, active, 0L, 0L);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        Long skuCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sku WHERE brand_id = ?", Long.class, id);
        if (skuCount != null && skuCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Brand tidak dapat dihapus karena masih digunakan oleh " + skuCount + " SKU.");
        }
        try {
            int deleted = jdbcTemplate.update("DELETE FROM brand WHERE brand_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Brand tidak dapat dihapus karena masih direferensikan oleh Site (site_brand) atau Promo.");
        }
    }

    record BrandHeaderRow(
            Integer brandId,
            String brandCode,
            String brandName,
            Integer unitId,
            String unitCode,
            String unitName,
            boolean unitIsActive,
            boolean isConsignment,
            Integer partnerId,
            String partnerName,
            boolean isActive,
            long totalSkus,
            long activeSkus,
            long totalPromos
    ) {}

    public record BrandDto(
            Integer brandId,
            String brandCode,
            String brandName,
            Integer unitId,
            String unitCode,
            String unitName,
            boolean isConsignment,
            Integer partnerId,
            String partnerName,
            boolean isActive,
            long totalSkus,
            long totalSites
    ) {}

    public record BrandSiteDto(
            Integer siteId,
            String siteCode,
            String siteName,
            boolean isActive,
            long terminalCount,
            boolean allUnitBrands
    ) {}

    public record BrandDetailDto(
            Integer brandId,
            String brandCode,
            String brandName,
            Integer unitId,
            String unitCode,
            String unitName,
            boolean unitIsActive,
            boolean isConsignment,
            Integer partnerId,
            String partnerName,
            boolean isActive,
            long totalSkus,
            long activeSkus,
            long totalSites,
            long totalPromos,
            List<BrandSiteDto> sites
    ) {}

    public record BrandPageDto(
            List<BrandDto> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record BrandRequest(
            Integer brandId,
            String brandCode,
            String brandName,
            Integer unitId,
            Boolean isConsignment,
            Integer partnerId,
            Boolean isActive
    ) {}
}
