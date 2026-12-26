package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Time;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.dto.PageResponse;
import pos.admin.entity.PromoEntity;
import pos.admin.repository.PromoRepository;

@RestController
@RequestMapping("/api/admin/promos")
public class PromoController {

    private static final String BASE_PROMO_LIST_SQL = """
            SELECT
                p.promo_id,
                p.promo_code,
                p.promo_name,
                p.promo_type,
                p.unit_id,
                u.unit_code,
                u.unit_name,
                p.brand_id,
                b.brand_code,
                b.brand_name,
                p.partner_id,
                prt.partner_name,
                p.start_at,
                p.end_at,
                p.priority,
                p.is_combinable,
                p.min_tx_amount,
                p.discount_type,
                p.discount_value,
                p.max_discount_amount,
                p.valid_days,
                p.valid_time_from,
                p.valid_time_to,
                p.sync_version,
                p.is_active,
                COALESCE(ic.item_count, 0) AS item_count,
                COALESCE(sc.site_count, 0) AS site_count,
                COALESCE(tc.tier_count, 0) AS tier_count
            FROM promo p
            LEFT JOIN unit u ON u.unit_id = p.unit_id
            LEFT JOIN brand b ON b.brand_id = p.brand_id
            LEFT JOIN partner prt ON prt.partner_id = p.partner_id
            LEFT JOIN (SELECT promo_id, COUNT(*) AS item_count FROM promo_item GROUP BY promo_id) ic ON ic.promo_id = p.promo_id
            LEFT JOIN (SELECT promo_id, COUNT(*) AS site_count FROM promo_site GROUP BY promo_id) sc ON sc.promo_id = p.promo_id
            LEFT JOIN (SELECT promo_id, COUNT(*) AS tier_count FROM promo_tier GROUP BY promo_id) tc ON tc.promo_id = p.promo_id
            WHERE 1=1
            """;

    private final PromoRepository promoRepository;
    private final JdbcTemplate jdbcTemplate;

    public PromoController(PromoRepository promoRepository, JdbcTemplate jdbcTemplate) {
        this.promoRepository = promoRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<PromoRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer brandId,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String promoType,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, unitId, brandId, partnerId, promoType, isActive, params);
        return queryPromos(
                BASE_PROMO_LIST_SQL + filterSql + " ORDER BY p.priority ASC, p.promo_id ASC",
                params.toArray()
        );
    }

    @GetMapping(params = "page")
    public PageResponse<PromoRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer brandId,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String promoType,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, unitId, brandId, partnerId, promoType, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM promo p LEFT JOIN unit u ON u.unit_id = p.unit_id WHERE 1=1" + filterSql,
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

        List<PromoRowDto> rows = queryPromos(
                BASE_PROMO_LIST_SQL + filterSql + " ORDER BY p.priority ASC, p.promo_id ASC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    private String buildFilterSql(
            String q,
            Integer unitId,
            Integer brandId,
            Integer partnerId,
            String promoType,
            Boolean isActive,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            sql.append(" AND (LOWER(p.promo_code) LIKE LOWER(?) OR LOWER(p.promo_name) LIKE LOWER(?))");
            String pattern = "%" + q.trim() + "%";
            params.add(pattern);
            params.add(pattern);
        }
        if (unitId != null) {
            sql.append(" AND p.unit_id = ?");
            params.add(unitId);
        }
        if (brandId != null) {
            sql.append(" AND p.brand_id = ?");
            params.add(brandId);
        }
        if (partnerId != null) {
            sql.append(" AND p.partner_id = ?");
            params.add(partnerId);
        }
        if (promoType != null && !promoType.isBlank()) {
            sql.append(" AND p.promo_type = ?");
            params.add(promoType.trim());
        }
        if (isActive != null) {
            sql.append(" AND p.is_active = ?");
            params.add(isActive);
        }
        return sql.toString();
    }

    private List<PromoRowDto> queryPromos(String sql, Object[] args) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Time timeFrom = rs.getTime("valid_time_from");
            Time timeTo = rs.getTime("valid_time_to");
            return new PromoRowDto(
                    rs.getLong("promo_id"),
                    rs.getString("promo_code"),
                    rs.getString("promo_name"),
                    rs.getString("promo_type"),
                    rs.getObject("unit_id") != null ? rs.getInt("unit_id") : null,
                    rs.getString("unit_code"),
                    rs.getString("unit_name"),
                    rs.getObject("brand_id") != null ? rs.getInt("brand_id") : null,
                    rs.getString("brand_code"),
                    rs.getString("brand_name"),
                    rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                    rs.getString("partner_name"),
                    rs.getTimestamp("start_at").toLocalDateTime(),
                    rs.getTimestamp("end_at").toLocalDateTime(),
                    rs.getInt("priority"),
                    rs.getBoolean("is_combinable"),
                    rs.getBigDecimal("min_tx_amount"),
                    rs.getString("discount_type"),
                    rs.getBigDecimal("discount_value"),
                    rs.getBigDecimal("max_discount_amount"),
                    rs.getString("valid_days"),
                    timeFrom != null ? timeFrom.toLocalTime() : null,
                    timeTo != null ? timeTo.toLocalTime() : null,
                    rs.getLong("sync_version"),
                    rs.getBoolean("is_active"),
                    rs.getLong("item_count"),
                    rs.getLong("site_count"),
                    rs.getLong("tier_count")
            );
        }, args);
    }

    @GetMapping("/target-options")
    public PromoTargetOptionsDto getTargetOptions() {
        List<UnitOptionDto> units = jdbcTemplate.query("""
                SELECT unit_id, unit_code, unit_name, is_active
                FROM unit
                ORDER BY unit_id ASC
                """, (rs, rowNum) -> new UnitOptionDto(
                rs.getInt("unit_id"),
                rs.getString("unit_code"),
                rs.getString("unit_name"),
                rs.getBoolean("is_active")
        ));

        List<PartnerOptionDto> partners = jdbcTemplate.query("""
                SELECT partner_id, partner_name, is_active
                FROM partner
                ORDER BY LOWER(partner_name) ASC, partner_id ASC
                """, (rs, rowNum) -> new PartnerOptionDto(
                rs.getInt("partner_id"),
                rs.getString("partner_name"),
                rs.getBoolean("is_active")
        ));

        List<SkuOptionDto> skus = jdbcTemplate.query("""
                SELECT s.sku_id, s.sku_code, s.sku_name, s.orictg, s.brand_id, b.brand_code, b.unit_id,
                       s.is_consignment, s.partner_id, p.partner_name, s.sellprice
                FROM sku s
                LEFT JOIN brand b ON b.brand_id = s.brand_id
                LEFT JOIN partner p ON p.partner_id = s.partner_id
                WHERE NOT s.sku_isdisabled AND s.sku_code IS NOT NULL
                ORDER BY s.sku_code ASC
                """, (rs, rowNum) -> new SkuOptionDto(
                rs.getLong("sku_id"),
                rs.getString("sku_code"),
                rs.getString("sku_name"),
                rs.getString("orictg"),
                rs.getObject("brand_id") != null ? rs.getInt("brand_id") : null,
                rs.getString("brand_code"),
                rs.getObject("unit_id") != null ? rs.getInt("unit_id") : null,
                rs.getBoolean("is_consignment"),
                rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                rs.getString("partner_name"),
                rs.getBigDecimal("sellprice")
        ));

        List<BrandOptionDto> brands = jdbcTemplate.query("""
                SELECT brand_id, brand_code, brand_name, unit_id, is_consignment, partner_id
                FROM brand
                WHERE is_active = TRUE
                ORDER BY brand_id ASC
                """, (rs, rowNum) -> new BrandOptionDto(
                rs.getInt("brand_id"),
                rs.getString("brand_code"),
                rs.getString("brand_name"),
                rs.getInt("unit_id"),
                rs.getBoolean("is_consignment"),
                rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null
        ));

        List<String> categories = jdbcTemplate.query("""
                SELECT DISTINCT orictg
                FROM sku
                WHERE orictg IS NOT NULL AND TRIM(orictg) <> ''
                ORDER BY orictg ASC
                """, (rs, rowNum) -> rs.getString("orictg"));

        Map<Integer, List<Integer>> unitsBySite = new HashMap<>();
        jdbcTemplate.query("SELECT site_id, unit_id FROM site_unit ORDER BY unit_id ASC", rs -> {
            unitsBySite.computeIfAbsent(rs.getInt("site_id"), k -> new ArrayList<>()).add(rs.getInt("unit_id"));
        });
        Map<Integer, List<Integer>> brandsBySite = new HashMap<>();
        jdbcTemplate.query("SELECT site_id, brand_id FROM site_brand ORDER BY brand_id ASC", rs -> {
            brandsBySite.computeIfAbsent(rs.getInt("site_id"), k -> new ArrayList<>()).add(rs.getInt("brand_id"));
        });

        List<SiteOptionDto> sites = jdbcTemplate.query("""
                SELECT site_id, site_code, site_name
                FROM site
                WHERE is_active = TRUE
                ORDER BY site_id ASC
                """, (rs, rowNum) -> {
            int sid = rs.getInt("site_id");
            return new SiteOptionDto(
                    sid,
                    rs.getString("site_code"),
                    rs.getString("site_name"),
                    unitsBySite.getOrDefault(sid, List.of()),
                    brandsBySite.getOrDefault(sid, List.of())
            );
        });

        return new PromoTargetOptionsDto(units, partners, skus, brands, categories, sites);
    }

    @GetMapping("/{id}/details")
    public PromoDetailDto getDetails(@PathVariable Long id) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));

        List<PromoSiteDto> sites = jdbcTemplate.query("""
                SELECT ps.site_id, s.site_code, s.site_name
                FROM promo_site ps
                JOIN site s ON s.site_id = ps.site_id
                WHERE ps.promo_id = ?
                ORDER BY ps.site_id ASC
                """, (rs, rowNum) -> new PromoSiteDto(
                rs.getInt("site_id"),
                rs.getString("site_code"),
                rs.getString("site_name")
        ), id);

        List<PromoItemDto> items = jdbcTemplate.query("""
                SELECT
                    pi.promo_item_id,
                    pi.promo_id,
                    pi.target_type,
                    pi.target_code,
                    pi.min_qty,
                    pi.item_role,
                    sk.sku_name,
                    b.brand_name,
                    un.unit_name
                FROM promo_item pi
                LEFT JOIN sku sk ON pi.target_type = 'SKU' AND sk.sku_code = pi.target_code
                LEFT JOIN brand b ON pi.target_type = 'BRAND' AND (b.brand_code = pi.target_code OR CAST(b.brand_id AS VARCHAR) = pi.target_code)
                LEFT JOIN unit un ON pi.target_type = 'UNIT' AND (un.unit_code = pi.target_code OR CAST(un.unit_id AS VARCHAR) = pi.target_code)
                WHERE pi.promo_id = ?
                ORDER BY pi.item_role DESC, pi.promo_item_id ASC
                """, (rs, rowNum) -> {
            String type = rs.getString("target_type");
            String code = rs.getString("target_code");
            String label = switch (type) {
                case "SKU" -> rs.getString("sku_name") != null ? rs.getString("sku_name") : code;
                case "BRAND" -> rs.getString("brand_name") != null ? rs.getString("brand_name") : code;
                case "UNIT" -> rs.getString("unit_name") != null ? ("Semua Barang Unit " + rs.getString("unit_name")) : ("Semua Barang Unit " + code);
                default -> "Kategori " + code;
            };
            return new PromoItemDto(
                    rs.getLong("promo_item_id"),
                    rs.getLong("promo_id"),
                    type,
                    code,
                    label,
                    rs.getBigDecimal("min_qty"),
                    rs.getString("item_role")
            );
        }, id);

        List<PromoTierDto> tiers = jdbcTemplate.query("""
                SELECT promo_tier_id, promo_id, min_qty, customer_tier, discount_type, discount_value
                FROM promo_tier
                WHERE promo_id = ?
                ORDER BY min_qty ASC, promo_tier_id ASC
                """, (rs, rowNum) -> new PromoTierDto(
                rs.getLong("promo_tier_id"),
                rs.getLong("promo_id"),
                rs.getBigDecimal("min_qty"),
                rs.getString("customer_tier"),
                rs.getString("discount_type"),
                rs.getBigDecimal("discount_value")
        ), id);

        return new PromoDetailDto(promo, sites, items, tiers);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> save(@RequestBody PromoEntity promo) {
        Objects.requireNonNull(promo);
        if (promo.getPromoCode() == null || promo.getPromoCode().isBlank()
                || promo.getPromoName() == null || promo.getPromoName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode promo dan nama promo wajib diisi.");
        }
        if (promo.getBrandId() != null) {
            List<Integer> brandUnits = jdbcTemplate.query(
                    "SELECT unit_id FROM brand WHERE brand_id = ?",
                    (rs, r) -> rs.getInt("unit_id"),
                    promo.getBrandId()
            );
            if (brandUnits.isEmpty()) {
                return ResponseEntity.badRequest().body("Brand yang dipilih tidak valid.");
            }
            if (promo.getUnitId() != null && !Objects.equals(brandUnits.get(0), promo.getUnitId())) {
                return ResponseEntity.badRequest().body("Brand yang dipilih tidak termasuk dalam Unit promo tersebut.");
            }
            if (promo.getPartnerId() != null) {
                List<Integer> brandPartners = jdbcTemplate.query(
                        "SELECT partner_id FROM brand WHERE brand_id = ?",
                        (rs, r) -> rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                        promo.getBrandId()
                );
                if (brandPartners.isEmpty() || !Objects.equals(brandPartners.get(0), promo.getPartnerId())) {
                    return ResponseEntity.badRequest().body("Brand yang dipilih tidak termasuk dalam irisan Unit dan Partner promo tersebut.");
                }
            }
        }
        if (promo.getStartAt() == null || promo.getEndAt() == null || promo.getEndAt().isBefore(promo.getStartAt())) {
            return ResponseEntity.badRequest().body("Periode selesai tidak boleh lebih awal dari periode mulai.");
        }
        if (promo.getPromoId() == null) {
            Long nextId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(promo_id), 0) + 1 FROM promo", Long.class);
            promo.setPromoId(nextId != null ? nextId : 1L);
        }
        if (promo.getPriority() == null) promo.setPriority(100);
        if (promo.getIsCombinable() == null) promo.setIsCombinable(false);
        if (promo.getMinTxAmount() == null) promo.setMinTxAmount(BigDecimal.ZERO);
        if (promo.getDiscountType() == null || promo.getDiscountType().isBlank()) promo.setDiscountType("NONE");
        if (promo.getDiscountValue() == null) promo.setDiscountValue(BigDecimal.ZERO);
        if (promo.getIsActive() == null) promo.setIsActive(true);
        if (promo.getValidDays() != null && promo.getValidDays().isBlank()) promo.setValidDays(null);

        promo.setSyncVersion(nextPromoSyncVersion());
        try {
            PromoEntity saved = promoRepository.save(promo);
            promoRepository.flush();
            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode promo sudah digunakan atau referensi Unit/Brand/Partner tidak valid.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Long id) {
        try {
            promoRepository.deleteById(Objects.requireNonNull(id));
            promoRepository.flush();
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Promo tidak dapat dihapus karena sudah digunakan pada transaksi penjualan. Silakan nonaktifkan promo.");
        }
    }

    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public PromoItemDto addItem(@PathVariable Long id, @RequestBody PromoItemRequest req) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        if (req.targetType() == null || req.targetCode() == null || req.targetCode().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target tipe dan kode wajib diisi");
        }
        String type = req.targetType().trim().toUpperCase();
        if (!List.of("UNIT", "BRAND", "CATEGORY", "SKU").contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target tipe tidak valid");
        }
        String code = req.targetCode().trim();
        validateItemAgainstPromoScope(promo, type, code);

        String role = (req.itemRole() != null && !req.itemRole().isBlank()) ? req.itemRole().trim().toUpperCase() : "TRIGGER";
        if (!List.of("TRIGGER", "REWARD").contains(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Peran item tidak valid");
        }
        BigDecimal minQty = (req.minQty() != null && req.minQty().compareTo(BigDecimal.ZERO) > 0)
                ? req.minQty()
                : BigDecimal.ONE;

        Long nextItemId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(promo_item_id), 0) + 1 FROM promo_item", Long.class);
        long itemId = nextItemId != null ? nextItemId : 1L;

        jdbcTemplate.update("""
                INSERT INTO promo_item (promo_item_id, promo_id, target_type, target_code, min_qty, item_role)
                VALUES (?, ?, ?, ?, ?, ?)
                """, itemId, id, type, code, minQty, role);
        bumpPromoSyncVersion(id);
        return new PromoItemDto(itemId, id, type, code, code, minQty, role);
    }

    private void validateItemAgainstPromoScope(PromoEntity promo, String type, String code) {
        if ("UNIT".equals(type)) {
            if (promo.getBrandId() != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Promo ini dibatasi untuk 1 Brand spesifik, tidak dapat menargetkan seluruh Unit.");
            }
            List<Integer> matchedUnits = jdbcTemplate.query(
                    "SELECT unit_id FROM unit WHERE unit_code = ? OR CAST(unit_id AS VARCHAR) = ?",
                    (rs, r) -> rs.getInt("unit_id"),
                    code, code
            );
            if (promo.getUnitId() != null && !matchedUnits.isEmpty() && !Objects.equals(matchedUnits.get(0), promo.getUnitId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Target Unit harus sama dengan Unit promo.");
            }
        } else if ("BRAND".equals(type)) {
            List<BrandScopeRow> matchedBrands = jdbcTemplate.query(
                    "SELECT brand_id, unit_id, partner_id FROM brand WHERE brand_code = ? OR CAST(brand_id AS VARCHAR) = ?",
                    (rs, r) -> new BrandScopeRow(
                            rs.getInt("brand_id"),
                            rs.getInt("unit_id"),
                            rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null
                    ),
                    code, code
            );
            if (!matchedBrands.isEmpty()) {
                BrandScopeRow b = matchedBrands.get(0);
                if (promo.getUnitId() != null && !Objects.equals(b.unitId(), promo.getUnitId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Brand target berada di Unit yang berbeda dengan Unit promo.");
                }
                if (promo.getBrandId() != null && !Objects.equals(b.brandId(), promo.getBrandId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Promo ini khusus untuk 1 Brand dan tidak dapat menambahkan Brand lain.");
                }
                if (promo.getPartnerId() != null && !Objects.equals(b.partnerId(), promo.getPartnerId())) {
                    Long partnerSkuInBrand = jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM sku WHERE brand_id = ? AND partner_id = ?",
                            Long.class, b.brandId(), promo.getPartnerId()
                    );
                    if (partnerSkuInBrand == null || partnerSkuInBrand == 0) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                "Promo ini khusus untuk SKU milik Partner terpilih; Brand tersebut tidak memiliki SKU milik Partner ini.");
                    }
                }
            }
        } else if ("SKU".equals(type)) {
            List<BrandScopeRow> skuScopes = jdbcTemplate.query("""
                    SELECT s.brand_id, b.unit_id, s.partner_id
                    FROM sku s
                    JOIN brand b ON b.brand_id = s.brand_id
                    WHERE s.sku_code = ?
                    """,
                    (rs, r) -> new BrandScopeRow(
                            rs.getInt("brand_id"),
                            rs.getInt("unit_id"),
                            rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null
                    ),
                    code
            );
            if (!skuScopes.isEmpty()) {
                BrandScopeRow sc = skuScopes.get(0);
                if (promo.getUnitId() != null && !Objects.equals(sc.unitId(), promo.getUnitId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "SKU berada di Unit yang berbeda dengan Unit promo.");
                }
                if (promo.getBrandId() != null && !Objects.equals(sc.brandId(), promo.getBrandId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "SKU bukan berasal dari Brand promo yang dipilih.");
                }
                if (promo.getPartnerId() != null && !Objects.equals(sc.partnerId(), promo.getPartnerId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Promo ini hanya berlaku untuk SKU milik Partner terpilih.");
                }
            }
        }
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        int deleted = jdbcTemplate.update(
                "DELETE FROM promo_item WHERE promo_id = ? AND promo_item_id = ?",
                id, itemId
        );
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item promo tidak ditemukan");
        }
        bumpPromoSyncVersion(id);
    }

    @PutMapping("/{id}/sites")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public List<Integer> updateSites(@PathVariable Long id, @RequestBody PromoSitesRequest req) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        List<Integer> siteIds = req.siteIds() != null
                ? req.siteIds().stream().filter(Objects::nonNull).distinct().toList()
                : List.of();
        for (Integer siteId : siteIds) {
            if (promo.getUnitId() != null) {
                List<Integer> siteUnits = jdbcTemplate.query(
                        "SELECT unit_id FROM site_unit WHERE site_id = ?",
                        (rs, r) -> rs.getInt("unit_id"),
                        siteId
                );
                if (!siteUnits.isEmpty() && !siteUnits.contains(promo.getUnitId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Cabang yang dipilih tidak memiliki Unit promo ini.");
                }
            }
            if (promo.getBrandId() != null) {
                List<Integer> siteBrands = jdbcTemplate.query(
                        "SELECT brand_id FROM site_brand WHERE site_id = ?",
                        (rs, r) -> rs.getInt("brand_id"),
                        siteId
                );
                if (!siteBrands.isEmpty() && !siteBrands.contains(promo.getBrandId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Cabang yang dipilih tidak menjual Brand promo ini.");
                }
            }
        }
        jdbcTemplate.update("DELETE FROM promo_site WHERE promo_id = ?", id);
        for (Integer siteId : siteIds) {
            jdbcTemplate.update("INSERT INTO promo_site (promo_id, site_id) VALUES (?, ?)", id, siteId);
        }
        bumpPromoSyncVersion(id);
        return siteIds;
    }

    @PostMapping("/{id}/tiers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public PromoTierDto addTier(@PathVariable Long id, @RequestBody PromoTierRequest req) {
        ensurePromoExists(id);
        BigDecimal minQty = (req.minQty() != null && req.minQty().compareTo(BigDecimal.ZERO) > 0)
                ? req.minQty()
                : BigDecimal.ONE;
        String customerTier = (req.customerTier() != null && !req.customerTier().isBlank())
                ? req.customerTier().trim().toUpperCase()
                : "ALL";
        String discountType = (req.discountType() != null && !req.discountType().isBlank())
                ? req.discountType().trim().toUpperCase()
                : "RATE";
        BigDecimal discountValue = req.discountValue() != null ? req.discountValue() : BigDecimal.ZERO;

        Long nextTierId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(promo_tier_id), 0) + 1 FROM promo_tier", Long.class);
        long tierId = nextTierId != null ? nextTierId : 1L;

        jdbcTemplate.update("""
                INSERT INTO promo_tier (promo_tier_id, promo_id, min_qty, customer_tier, discount_type, discount_value)
                VALUES (?, ?, ?, ?, ?, ?)
                """, tierId, id, minQty, customerTier, discountType, discountValue);
        bumpPromoSyncVersion(id);
        return new PromoTierDto(tierId, id, minQty, customerTier, discountType, discountValue);
    }

    @DeleteMapping("/{id}/tiers/{tierId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void deleteTier(@PathVariable Long id, @PathVariable Long tierId) {
        int deleted = jdbcTemplate.update(
                "DELETE FROM promo_tier WHERE promo_id = ? AND promo_tier_id = ?",
                id, tierId
        );
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tier promo tidak ditemukan");
        }
        bumpPromoSyncVersion(id);
    }

    private void ensurePromoExists(Long id) {
        if (!promoRepository.existsById(Objects.requireNonNull(id))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan");
        }
    }

    private long nextPromoSyncVersion() {
        Long next = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM promo", Long.class);
        return next != null ? next : 1L;
    }

    private void bumpPromoSyncVersion(Long promoId) {
        long next = nextPromoSyncVersion();
        jdbcTemplate.update("UPDATE promo SET sync_version = ? WHERE promo_id = ?", next, promoId);
    }

    record BrandScopeRow(Integer brandId, Integer unitId, Integer partnerId) {}

    public record PromoRowDto(
            Long promoId,
            String promoCode,
            String promoName,
            String promoType,
            Integer unitId,
            String unitCode,
            String unitName,
            Integer brandId,
            String brandCode,
            String brandName,
            Integer partnerId,
            String partnerName,
            LocalDateTime startAt,
            LocalDateTime endAt,
            Integer priority,
            boolean isCombinable,
            BigDecimal minTxAmount,
            String discountType,
            BigDecimal discountValue,
            BigDecimal maxDiscountAmount,
            String validDays,
            LocalTime validTimeFrom,
            LocalTime validTimeTo,
            Long syncVersion,
            boolean isActive,
            long itemCount,
            long siteCount,
            long tierCount
    ) {}

    public record PromoSiteDto(Integer siteId, String siteCode, String siteName) {}

    public record PromoItemDto(
            Long promoItemId,
            Long promoId,
            String targetType,
            String targetCode,
            String targetLabel,
            BigDecimal minQty,
            String itemRole
    ) {}

    public record PromoTierDto(
            Long promoTierId,
            Long promoId,
            BigDecimal minQty,
            String customerTier,
            String discountType,
            BigDecimal discountValue
    ) {}

    public record PromoDetailDto(
            PromoEntity promo,
            List<PromoSiteDto> sites,
            List<PromoItemDto> items,
            List<PromoTierDto> tiers
    ) {}

    public record PromoItemRequest(String targetType, String targetCode, BigDecimal minQty, String itemRole) {}

    public record PromoSitesRequest(List<Integer> siteIds) {}

    public record PromoTierRequest(BigDecimal minQty, String customerTier, String discountType, BigDecimal discountValue) {}

    public record UnitOptionDto(Integer unitId, String unitCode, String unitName, boolean isActive) {}

    public record PartnerOptionDto(Integer partnerId, String partnerName, boolean isActive) {}

    public record SkuOptionDto(
            Long skuId,
            String skuCode,
            String skuName,
            String category,
            Integer brandId,
            String brandCode,
            Integer unitId,
            boolean isConsignment,
            Integer partnerId,
            String partnerName,
            BigDecimal sellprice
    ) {}

    public record BrandOptionDto(
            Integer brandId,
            String brandCode,
            String brandName,
            Integer unitId,
            boolean isConsignment,
            Integer partnerId
    ) {}

    public record SiteOptionDto(
            Integer siteId,
            String siteCode,
            String siteName,
            List<Integer> unitIds,
            List<Integer> explicitBrandIds
    ) {}

    public record PromoTargetOptionsDto(
            List<UnitOptionDto> units,
            List<PartnerOptionDto> partners,
            List<SkuOptionDto> skus,
            List<BrandOptionDto> brands,
            List<String> categories,
            List<SiteOptionDto> sites
    ) {}
}
