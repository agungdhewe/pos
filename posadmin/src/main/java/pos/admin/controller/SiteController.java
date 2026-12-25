package pos.admin.controller;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
import pos.admin.entity.SiteEntity;
import pos.admin.repository.SiteRepository;

@RestController
@RequestMapping("/api/admin/sites")
public class SiteController {

    private static final Pattern SIMPLE_EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final SiteRepository siteRepository;
    private final JdbcTemplate jdbcTemplate;

    public SiteController(SiteRepository siteRepository, JdbcTemplate jdbcTemplate) {
        this.siteRepository = siteRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<SiteRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer brandId,
            @RequestParam(required = false) Short sitetypeId,
            @RequestParam(required = false) Short sitegradeId,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String whereClause = buildFilterClause(q, unitId, brandId, sitetypeId, sitegradeId, isActive, params);
        return querySites(whereClause + " ORDER BY s.site_id ASC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<SiteRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer brandId,
            @RequestParam(required = false) Short sitetypeId,
            @RequestParam(required = false) Short sitegradeId,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String whereClause = buildFilterClause(q, unitId, brandId, sitetypeId, sitegradeId, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM site s" + whereClause,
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

        List<SiteRowDto> rows = querySites(whereClause + " ORDER BY s.site_id ASC LIMIT ? OFFSET ?", dataParams.toArray());
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    private String buildFilterClause(
            String q,
            Integer unitId,
            Integer brandId,
            Short sitetypeId,
            Short sitegradeId,
            Boolean isActive,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder(" WHERE 1=1");
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            sql.append(" AND (LOWER(s.site_code) LIKE LOWER(?) OR LOWER(s.site_name) LIKE LOWER(?))");
            params.add(kw);
            params.add(kw);
        }
        if (unitId != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM site_unit su WHERE su.site_id = s.site_id AND su.unit_id = ?)");
            params.add(unitId);
        }
        if (brandId != null) {
            sql.append("""
                     AND (
                        (EXISTS (SELECT 1 FROM site_brand sb WHERE sb.site_id = s.site_id)
                         AND EXISTS (SELECT 1 FROM site_brand sb WHERE sb.site_id = s.site_id AND sb.brand_id = ?))
                        OR
                        (NOT EXISTS (SELECT 1 FROM site_brand sb WHERE sb.site_id = s.site_id)
                         AND EXISTS (
                             SELECT 1 FROM site_unit su
                             JOIN brand b ON b.unit_id = su.unit_id
                             WHERE su.site_id = s.site_id AND b.brand_id = ?
                         ))
                    )
                    """);
            params.add(brandId);
            params.add(brandId);
        }
        if (sitetypeId != null) {
            sql.append(" AND s.sitetype_id = ?");
            params.add(sitetypeId);
        }
        if (sitegradeId != null) {
            sql.append(" AND s.sitegrade_id = ?");
            params.add(sitegradeId);
        }
        if (isActive != null) {
            sql.append(" AND s.is_active = ?");
            params.add(isActive);
        }
        return sql.toString();
    }

    private List<SiteRowDto> querySites(String whereAndOrderSql, Object[] args) {
        Map<Integer, List<SiteUnitDto>> unitsBySite = new HashMap<>();
        jdbcTemplate.query("""
                SELECT su.site_id, u.unit_id, u.unit_code, u.unit_name, u.is_active
                FROM site_unit su
                JOIN unit u ON u.unit_id = su.unit_id
                ORDER BY u.unit_id ASC
                """, rs -> {
            int sid = rs.getInt("site_id");
            unitsBySite.computeIfAbsent(sid, k -> new ArrayList<>())
                    .add(new SiteUnitDto(
                            rs.getInt("unit_id"),
                            rs.getString("unit_code"),
                            rs.getString("unit_name"),
                            rs.getBoolean("is_active")
                    ));
        });

        Map<Integer, List<SiteBrandDto>> allBrandsByUnit = new HashMap<>();
        jdbcTemplate.query("""
                SELECT b.brand_id, b.brand_code, b.brand_name, b.unit_id, u.unit_code, b.is_active
                FROM brand b
                JOIN unit u ON u.unit_id = b.unit_id
                ORDER BY b.brand_id ASC
                """, rs -> {
            int uid = rs.getInt("unit_id");
            allBrandsByUnit.computeIfAbsent(uid, k -> new ArrayList<>())
                    .add(new SiteBrandDto(
                            rs.getInt("brand_id"),
                            rs.getString("brand_code"),
                            rs.getString("brand_name"),
                            uid,
                            rs.getString("unit_code"),
                            rs.getBoolean("is_active")
                    ));
        });

        Map<Integer, List<SiteBrandDto>> explicitBrandsBySite = new HashMap<>();
        jdbcTemplate.query("""
                SELECT sb.site_id, b.brand_id, b.brand_code, b.brand_name, b.unit_id, u.unit_code, b.is_active
                FROM site_brand sb
                JOIN brand b ON b.brand_id = sb.brand_id
                JOIN unit u ON u.unit_id = b.unit_id
                ORDER BY b.brand_id ASC
                """, rs -> {
            int sid = rs.getInt("site_id");
            explicitBrandsBySite.computeIfAbsent(sid, k -> new ArrayList<>())
                    .add(new SiteBrandDto(
                            rs.getInt("brand_id"),
                            rs.getString("brand_code"),
                            rs.getString("brand_name"),
                            rs.getInt("unit_id"),
                            rs.getString("unit_code"),
                            rs.getBoolean("is_active")
                    ));
        });

        String sql = """
                SELECT
                    s.site_id,
                    s.site_code,
                    s.site_name,
                    s.site_title,
                    s.site_address,
                    s.site_phone,
                    s.site_email,
                    s.sitetype_id,
                    st.sitetype_name,
                    s.sitegrade_id,
                    sg.sitegrade_name,
                    s.updated_at,
                    s.sync_version,
                    s.is_active,
                    COALESCE(tc.term_count, 0) AS terminal_count
                FROM site s
                JOIN sitetype st ON st.sitetype_id = s.sitetype_id
                JOIN sitegrade sg ON sg.sitegrade_id = s.sitegrade_id
                LEFT JOIN (SELECT site_id, COUNT(*) AS term_count FROM terminal GROUP BY site_id) tc ON tc.site_id = s.site_id
                """ + whereAndOrderSql;

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            int sid = rs.getInt("site_id");
            List<SiteUnitDto> units = unitsBySite.getOrDefault(sid, List.of());
            List<Integer> uIds = units.stream().map(SiteUnitDto::unitId).toList();

            List<SiteBrandDto> explicit = explicitBrandsBySite.getOrDefault(sid, List.of());
            List<Integer> bIds = explicit.stream().map(SiteBrandDto::brandId).toList();
            boolean allUnitBrands = explicit.isEmpty();

            List<SiteBrandDto> effective;
            if (allUnitBrands) {
                effective = new ArrayList<>();
                for (Integer uid : uIds) {
                    effective.addAll(allBrandsByUnit.getOrDefault(uid, List.of()));
                }
            } else {
                effective = explicit;
            }

            Timestamp upd = rs.getTimestamp("updated_at");
            return new SiteRowDto(
                    sid,
                    rs.getString("site_code"),
                    rs.getString("site_name"),
                    rs.getString("site_title"),
                    rs.getString("site_address"),
                    rs.getString("site_phone"),
                    rs.getString("site_email"),
                    rs.getShort("sitetype_id"),
                    rs.getString("sitetype_name"),
                    rs.getShort("sitegrade_id"),
                    rs.getString("sitegrade_name"),
                    upd != null ? upd.toLocalDateTime() : null,
                    rs.getLong("sync_version"),
                    rs.getBoolean("is_active"),
                    rs.getLong("terminal_count"),
                    allUnitBrands,
                    uIds,
                    units,
                    bIds,
                    explicit,
                    effective
            );
        }, args);
    }

    @GetMapping("/{id}")
    public SiteRowDto findById(@PathVariable Integer id) {
        return findAll(null, null, null, null, null, null).stream()
                .filter(s -> Objects.equals(s.siteId(), id))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cabang tidak ditemukan"));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody SiteSaveRequest req) {
        if (req.siteCode() == null || req.siteCode().isBlank()
                || req.siteName() == null || req.siteName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode dan nama cabang wajib diisi.");
        }
        if (req.sitetypeId() == null || req.sitegradeId() == null) {
            return ResponseEntity.badRequest().body("Tipe site (sitetype) dan grade site (sitegrade) wajib dipilih.");
        }

        String siteTitle = trimToNull(req.siteTitle());
        String siteAddress = trimToNull(req.siteAddress());
        String sitePhone = trimToNull(req.sitePhone());
        String siteEmail = trimToNull(req.siteEmail());

        if (siteTitle != null && siteTitle.length() > 150) {
            return ResponseEntity.badRequest().body("Site title maksimal 150 karakter.");
        }
        if (siteAddress != null && siteAddress.length() > 500) {
            return ResponseEntity.badRequest().body("Alamat site maksimal 500 karakter.");
        }
        if (sitePhone != null && sitePhone.length() > 30) {
            return ResponseEntity.badRequest().body("Nomor telepon site maksimal 30 karakter.");
        }
        if (siteEmail != null) {
            if (siteEmail.length() > 100 || !SIMPLE_EMAIL_PATTERN.matcher(siteEmail).matches()) {
                return ResponseEntity.badRequest().body("Format email site tidak valid (maksimal 100 karakter).");
            }
        }
        List<Integer> unitIds = req.unitIds() != null
                ? req.unitIds().stream().filter(Objects::nonNull).distinct().toList()
                : List.of();
        if (unitIds.isEmpty()) {
            return ResponseEntity.badRequest().body("Minimal 1 Unit Bisnis wajib dipilih untuk Cabang (Site).");
        }

        List<Integer> brandIds = req.brandIds() != null
                ? req.brandIds().stream().filter(Objects::nonNull).distinct().toList()
                : List.of();
        Set<Integer> unitIdSet = new HashSet<>(unitIds);
        for (Integer bid : brandIds) {
            List<Integer> bUnits = jdbcTemplate.query(
                    "SELECT unit_id FROM brand WHERE brand_id = ?",
                    (rs, r) -> rs.getInt("unit_id"),
                    bid
            );
            if (bUnits.isEmpty() || !unitIdSet.contains(bUnits.get(0))) {
                return ResponseEntity.badRequest()
                        .body("Brand ID " + bid + " tidak berasal dari Unit yang dipilih pada Cabang ini.");
            }
        }

        SiteEntity site;
        Integer siteId = req.siteId();
        if (siteId != null) {
            site = siteRepository.findById(siteId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Site ID tidak ditemukan"));
        } else {
            Integer nextId = jdbcTemplate.queryForObject(
                    "SELECT GREATEST(nextval('site_id_seq')::int, COALESCE((SELECT MAX(site_id) + 1 FROM site), 1))",
                    Integer.class
            );
            siteId = nextId != null ? nextId : 1;
            site = new SiteEntity();
            site.setSiteId(siteId);
        }

        site.setSiteCode(req.siteCode().trim());
        site.setSiteName(req.siteName().trim());
        site.setSiteTitle(siteTitle);
        site.setSiteAddress(siteAddress);
        site.setSitePhone(sitePhone);
        site.setSiteEmail(siteEmail);
        site.setSitetypeId(req.sitetypeId());
        site.setSitegradeId(req.sitegradeId());
        site.setIsActive(req.isActive() == null || req.isActive());
        site.setUpdatedAt(LocalDateTime.now());

        Long nextSync = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM site", Long.class);
        site.setSyncVersion(nextSync != null ? nextSync : 1L);

        try {
            SiteEntity saved = siteRepository.save(site);
            siteRepository.flush();

            jdbcTemplate.update("DELETE FROM site_brand WHERE site_id = ?", siteId);
            jdbcTemplate.update("DELETE FROM site_unit WHERE site_id = ?", siteId);

            for (Integer uid : unitIds) {
                jdbcTemplate.update("INSERT INTO site_unit (site_id, unit_id) VALUES (?, ?)", siteId, uid);
            }
            for (Integer bid : brandIds) {
                jdbcTemplate.update("INSERT INTO site_brand (site_id, brand_id) VALUES (?, ?)", siteId, bid);
            }
            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode cabang sudah digunakan atau referensi Unit/Brand tidak valid.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        try {
            siteRepository.deleteById(Objects.requireNonNull(id));
            siteRepository.flush();
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Cabang tidak dapat dihapus karena masih direferensikan oleh Terminal, Salesperson, atau Transaksi.");
        }
    }

    private static String trimToNull(String val) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record SiteUnitDto(Integer unitId, String unitCode, String unitName, boolean isActive) {}

    public record SiteBrandDto(
            Integer brandId,
            String brandCode,
            String brandName,
            Integer unitId,
            String unitCode,
            boolean isActive
    ) {}

    public record SiteRowDto(
            Integer siteId,
            String siteCode,
            String siteName,
            String siteTitle,
            String siteAddress,
            String sitePhone,
            String siteEmail,
            Short sitetypeId,
            String sitetypeName,
            Short sitegradeId,
            String sitegradeName,
            LocalDateTime updatedAt,
            Long syncVersion,
            boolean isActive,
            long terminalCount,
            boolean allUnitBrands,
            List<Integer> unitIds,
            List<SiteUnitDto> units,
            List<Integer> brandIds,
            List<SiteBrandDto> explicitBrands,
            List<SiteBrandDto> effectiveBrands
    ) {}

    public record SiteSaveRequest(
            Integer siteId,
            String siteCode,
            String siteName,
            String siteTitle,
            String siteAddress,
            String sitePhone,
            String siteEmail,
            Short sitetypeId,
            Short sitegradeId,
            Boolean isActive,
            List<Integer> unitIds,
            List<Integer> brandIds
    ) {}
}
