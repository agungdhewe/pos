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
@RequestMapping("/api/admin/partners")
public class PartnerController {

    private static final String BASE_SELECT_SQL = """
            SELECT
                p.partner_id,
                p.partner_name,
                p.is_active,
                COALESCE(bc.brand_count, 0) AS total_brands,
                COALESCE(sk.sku_count, 0) AS total_skus,
                COALESCE(pr.promo_count, 0) AS total_promos,
                COALESCE(sp.sp_count, 0) AS total_salespersons,
                COALESCE(us.user_count, 0) AS total_users
            FROM partner p
            LEFT JOIN (SELECT partner_id, COUNT(*) AS brand_count FROM brand WHERE partner_id IS NOT NULL GROUP BY partner_id) bc ON bc.partner_id = p.partner_id
            LEFT JOIN (SELECT partner_id, COUNT(*) AS sku_count FROM sku WHERE partner_id IS NOT NULL GROUP BY partner_id) sk ON sk.partner_id = p.partner_id
            LEFT JOIN (SELECT partner_id, COUNT(*) AS promo_count FROM promoitem WHERE partner_id IS NOT NULL GROUP BY partner_id) pr ON pr.partner_id = p.partner_id
            LEFT JOIN (SELECT partner_id, COUNT(*) AS sp_count FROM salesperson WHERE partner_id IS NOT NULL GROUP BY partner_id) sp ON sp.partner_id = p.partner_id
            LEFT JOIN (SELECT partner_id, COUNT(*) AS user_count FROM "user" WHERE partner_id IS NOT NULL GROUP BY partner_id) us ON us.partner_id = p.partner_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public PartnerController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'MARKETING', 'PARTNER')")
    public List<PartnerDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(q, isActive, resolveCallerPartnerId(), params);
        return queryRows(BASE_SELECT_SQL + where + " ORDER BY p.partner_id ASC", params.toArray());
    }

    @GetMapping("/options")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'MARKETING', 'PARTNER')")
    public List<PartnerOptionDto> findOptions(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String where = buildWhereClause(q, isActive, resolveCallerPartnerId(), params);
        return jdbcTemplate.query(
                "SELECT p.partner_id, p.partner_name, p.is_active FROM partner p"
                        + where
                        + " ORDER BY LOWER(p.partner_name) ASC, p.partner_id ASC",
                (rs, rowNum) -> new PartnerOptionDto(
                        rs.getInt("partner_id"),
                        rs.getString("partner_name"),
                        rs.getBoolean("is_active")
                ),
                params.toArray()
        );
    }

    @GetMapping(params = "page")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'MARKETING', 'PARTNER')")
    public PageResponse<PartnerDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String where = buildWhereClause(q, isActive, resolveCallerPartnerId(), filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM partner p" + where,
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

        List<PartnerDto> rows = queryRows(
                BASE_SELECT_SQL + where + " ORDER BY p.partner_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'SUPERVISOR', 'MARKETING', 'PARTNER')")
    public PartnerDetailDto findById(@PathVariable Integer id) {
        Integer callerPartnerId = resolveCallerPartnerId();
        if (callerPartnerId != null && !Objects.equals(callerPartnerId, id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Akses ditolak: Anda hanya dapat melihat data partner Anda sendiri.");
        }
        List<PartnerDto> headers = queryRows(
                BASE_SELECT_SQL + " WHERE p.partner_id = ?",
                new Object[]{id}
        );
        if (headers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Partner tidak ditemukan");
        }
        PartnerDto h = headers.getFirst();

        Long activeSkuRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sku WHERE partner_id = ? AND NOT sku_isdisabled",
                Long.class,
                id
        );
        long activeSkus = activeSkuRes != null ? activeSkuRes : 0L;

        List<PartnerBrandDto> brands = jdbcTemplate.query("""
                SELECT
                    b.brand_id,
                    b.brand_code,
                    b.brand_name,
                    u.unit_code,
                    u.unit_name,
                    COALESCE(sk.sku_count, 0) AS sku_count,
                    b.is_active
                FROM brand b
                JOIN unit u ON u.unit_id = b.unit_id
                LEFT JOIN (SELECT brand_id, COUNT(*) AS sku_count FROM sku GROUP BY brand_id) sk ON sk.brand_id = b.brand_id
                WHERE b.partner_id = ?
                ORDER BY b.brand_id ASC
                """,
                (rs, rowNum) -> new PartnerBrandDto(
                        rs.getInt("brand_id"),
                        rs.getString("brand_code"),
                        rs.getString("brand_name"),
                        rs.getString("unit_code"),
                        rs.getString("unit_name"),
                        rs.getLong("sku_count"),
                        rs.getBoolean("is_active")
                ),
                id
        );

        List<PartnerUserDto> users = jdbcTemplate.query("""
                SELECT
                    u.user_id,
                    u.username,
                    u.full_name,
                    u.email,
                    r.role_code,
                    u.is_active
                FROM "user" u
                JOIN role r ON r.role_id = u.role_id
                WHERE u.partner_id = ?
                ORDER BY u.user_id ASC
                """,
                (rs, rowNum) -> new PartnerUserDto(
                        rs.getLong("user_id"),
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getString("email"),
                        rs.getString("role_code"),
                        rs.getBoolean("is_active")
                ),
                id
        );

        List<PartnerSalespersonDto> salespersons = jdbcTemplate.query("""
                SELECT
                    sp.salesperson_id,
                    sp.salesperson_code,
                    sp.salesperson_name,
                    s.site_code,
                    s.site_name,
                    sp.is_active
                FROM salesperson sp
                JOIN site s ON s.site_id = sp.site_id
                WHERE sp.partner_id = ?
                ORDER BY sp.salesperson_id ASC
                """,
                (rs, rowNum) -> new PartnerSalespersonDto(
                        rs.getLong("salesperson_id"),
                        rs.getString("salesperson_code"),
                        rs.getString("salesperson_name"),
                        rs.getString("site_code"),
                        rs.getString("site_name"),
                        rs.getBoolean("is_active")
                ),
                id
        );

        return new PartnerDetailDto(
                h.partnerId(),
                h.partnerName(),
                h.isActive(),
                h.totalBrands(),
                h.totalSkus(),
                activeSkus,
                h.totalPromos(),
                h.totalSalespersons(),
                h.totalUsers(),
                brands,
                users,
                salespersons
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody PartnerRequest req) {
        String name = req.partnerName() != null ? req.partnerName().trim() : "";
        if (name.isEmpty()) {
            return ResponseEntity.badRequest().body("Nama partner wajib diisi.");
        }
        if (name.length() > 255) {
            return ResponseEntity.badRequest().body("Nama partner maksimal 255 karakter.");
        }
        boolean active = req.isActive() == null || req.isActive();

        try {
            Integer id = req.partnerId();
            if (id != null) {
                int updated = jdbcTemplate.update(
                        "UPDATE partner SET partner_name = ?, is_active = ? WHERE partner_id = ?",
                        name, active, id
                );
                if (updated == 0) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Partner ID tidak ditemukan");
                }
            } else {
                Integer nextId = jdbcTemplate.queryForObject(
                        "SELECT GREATEST(nextval('partner_id_seq')::integer, COALESCE((SELECT MAX(partner_id) + 1 FROM partner), 1))",
                        Integer.class
                );
                id = nextId != null ? nextId : 1;
                jdbcTemplate.update(
                        "INSERT INTO partner (partner_id, partner_name, is_active) VALUES (?, ?, ?)",
                        id, name, active
                );
            }
            return ResponseEntity.ok(new PartnerDto(id, name, active, 0L, 0L, 0L, 0L, 0L));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Nama partner sudah digunakan.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        try {
            int deleted = jdbcTemplate.update("DELETE FROM partner WHERE partner_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Partner tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Partner tidak dapat dihapus karena masih direferensikan oleh Brand, SKU, Promo, Salesperson, Pengguna, atau Transaksi.");
        }
    }

    private Integer resolveCallerPartnerId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null || auth.getName().isBlank()) {
            return null;
        }
        List<Integer> rows = jdbcTemplate.query(
                "SELECT partner_id FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                (rs, rowNum) -> rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                auth.getName()
        );
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private String buildWhereClause(String q, Boolean isActive, Integer callerPartnerId, List<Object> params) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        if (callerPartnerId != null) {
            where.append(" AND p.partner_id = ?");
            params.add(callerPartnerId);
        }
        if (q != null && !q.isBlank()) {
            where.append(" AND LOWER(p.partner_name) LIKE LOWER(?)");
            params.add("%" + q.trim() + "%");
        }
        if (isActive != null) {
            where.append(" AND p.is_active = ?");
            params.add(isActive);
        }
        return where.toString();
    }

    private List<PartnerDto> queryRows(String sql, Object[] args) {
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new PartnerDto(
                        rs.getInt("partner_id"),
                        rs.getString("partner_name"),
                        rs.getBoolean("is_active"),
                        rs.getLong("total_brands"),
                        rs.getLong("total_skus"),
                        rs.getLong("total_promos"),
                        rs.getLong("total_salespersons"),
                        rs.getLong("total_users")
                ),
                args
        );
    }

    public record PartnerDto(
            Integer partnerId,
            String partnerName,
            boolean isActive,
            long totalBrands,
            long totalSkus,
            long totalPromos,
            long totalSalespersons,
            long totalUsers
    ) {}

    public record PartnerBrandDto(
            Integer brandId,
            String brandCode,
            String brandName,
            String unitCode,
            String unitName,
            long skuCount,
            boolean isActive
    ) {}

    public record PartnerUserDto(
            Long userId,
            String username,
            String fullName,
            String email,
            String roleCode,
            boolean isActive
    ) {}

    public record PartnerSalespersonDto(
            Long salespersonId,
            String salespersonCode,
            String salespersonName,
            String siteCode,
            String siteName,
            boolean isActive
    ) {}

    public record PartnerDetailDto(
            Integer partnerId,
            String partnerName,
            boolean isActive,
            long totalBrands,
            long totalSkus,
            long activeSkus,
            long totalPromos,
            long totalSalespersons,
            long totalUsers,
            List<PartnerBrandDto> brands,
            List<PartnerUserDto> users,
            List<PartnerSalespersonDto> salespersons
    ) {}

    public record PartnerOptionDto(Integer partnerId, String partnerName, boolean isActive) {}

    public record PartnerRequest(Integer partnerId, String partnerName, Boolean isActive) {}
}
