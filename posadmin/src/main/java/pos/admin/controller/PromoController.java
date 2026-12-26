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
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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
@RequestMapping({"/api/admin/promoitems", "/api/admin/promos"})
public class PromoController {

    private static final String BASE_PROMO_LIST_SQL = """
            SELECT
                p.promoitem_id,
                p.promoitem_code,
                p.promoitem_name,
                p.promoitem_type,
                p.unit_id,
                u.unit_code,
                u.unit_name,
                p.partner_id,
                prt.partner_name,
                p.start_at,
                p.end_at,
                CASE
                    WHEN p.end_at < CURRENT_TIMESTAMP THEN 'FINISH'
                    WHEN p.start_at > CURRENT_TIMESTAMP THEN 'PENDING'
                    ELSE 'RUNNING'
                END AS schedule_status,
                p.priority,
                p.is_combinable,
                p.min_tx_amount,
                p.item_match_mode,
                p.trigger_qty,
                p.reward_qty,
                p.discount_type,
                p.discount_value,
                p.bundle_price,
                p.max_discount_amount,
                p.valid_days,
                p.valid_time_from,
                p.valid_time_to,
                p.sync_version,
                p.is_active,
                COALESCE(ic.item_count, 0) AS item_count,
                COALESCE(sc.site_count, 0) AS site_count,
                COALESCE(tc.tier_count, 0) AS tier_count
            FROM promoitem p
            LEFT JOIN unit u ON u.unit_id = p.unit_id
            LEFT JOIN partner prt ON prt.partner_id = p.partner_id
            LEFT JOIN (SELECT promoitem_id, COUNT(*) AS item_count FROM promoitem_target GROUP BY promoitem_id) ic ON ic.promoitem_id = p.promoitem_id
            LEFT JOIN (SELECT promoitem_id, COUNT(*) AS site_count FROM promoitem_site GROUP BY promoitem_id) sc ON sc.promoitem_id = p.promoitem_id
            LEFT JOIN (SELECT promoitem_id, COUNT(*) AS tier_count FROM promoitem_tier GROUP BY promoitem_id) tc ON tc.promoitem_id = p.promoitem_id
            WHERE 1=1
            """;

    private static final String PROMO_ORDER_BY_SQL = """
             ORDER BY
                CASE
                    WHEN p.end_at < CURRENT_TIMESTAMP THEN 3
                    WHEN p.start_at > CURRENT_TIMESTAMP THEN 2
                    ELSE 1
                END ASC,
                CASE WHEN p.end_at < CURRENT_TIMESTAMP THEN NULL ELSE p.start_at END ASC,
                p.end_at DESC,
                p.priority ASC,
                p.promoitem_id ASC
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
            @RequestParam(required = false) String scheduleStatus,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, unitId, brandId, partnerId, promoType, scheduleStatus, isActive, params);
        return queryPromos(
                BASE_PROMO_LIST_SQL + filterSql + PROMO_ORDER_BY_SQL,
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
            @RequestParam(required = false) String scheduleStatus,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, unitId, brandId, partnerId, promoType, scheduleStatus, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM promoitem p LEFT JOIN unit u ON u.unit_id = p.unit_id WHERE 1=1" + filterSql,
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
                BASE_PROMO_LIST_SQL + filterSql + PROMO_ORDER_BY_SQL + " LIMIT ? OFFSET ?",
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
            String scheduleStatus,
            Boolean isActive,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder();
        if (q != null && !q.isBlank()) {
            sql.append(" AND (LOWER(p.promoitem_code) LIKE LOWER(?) OR LOWER(p.promoitem_name) LIKE LOWER(?))");
            String pattern = "%" + q.trim() + "%";
            params.add(pattern);
            params.add(pattern);
        }
        if (unitId != null) {
            sql.append(" AND p.unit_id = ?");
            params.add(unitId);
        }
        if (brandId != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM promoitem_brand pb WHERE pb.promoitem_id = p.promoitem_id AND pb.brand_id = ?)");
            params.add(brandId);
        }
        if (partnerId != null) {
            sql.append(" AND p.partner_id = ?");
            params.add(partnerId);
        }
        if (promoType != null && !promoType.isBlank()) {
            sql.append(" AND p.promoitem_type = ?");
            params.add(promoType.trim());
        }
        if (scheduleStatus != null && !scheduleStatus.isBlank()) {
            switch (scheduleStatus.trim().toUpperCase()) {
                case "RUNNING" -> sql.append(" AND p.start_at <= CURRENT_TIMESTAMP AND p.end_at >= CURRENT_TIMESTAMP");
                case "PENDING" -> sql.append(" AND p.start_at > CURRENT_TIMESTAMP");
                case "FINISH" -> sql.append(" AND p.end_at < CURRENT_TIMESTAMP");
                default -> { }
            }
        }
        if (isActive != null) {
            sql.append(" AND p.is_active = ?");
            params.add(isActive);
        }
        UserPromoScope scope = resolveUserPromoScope();
        if (scope.partnerId() != null) {
            sql.append(" AND p.partner_id = ?");
            params.add(scope.partnerId());
        }
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty()) {
            sql.append(" AND (p.unit_id IN (");
            for (int i = 0; i < scope.allowedUnitIds().size(); i++) {
                if (i > 0) sql.append(", ");
                sql.append("?");
                params.add(scope.allowedUnitIds().get(i));
            }
            sql.append(") OR p.unit_id IS NULL)");
        }
        return sql.toString();
    }

    private record UserPromoScope(Integer partnerId, List<Integer> allowedUnitIds) {}

    private UserPromoScope resolveUserPromoScope() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || auth.getName().isBlank()) {
            return new UserPromoScope(null, List.of());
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
        return new UserPromoScope(partnerId, unitIds);
    }

    private Map<Long, List<PromoBrandDto>> loadAllPromoBrands() {
        Map<Long, List<PromoBrandDto>> map = new HashMap<>();
        jdbcTemplate.query("""
                SELECT pb.promoitem_id, b.brand_id, b.brand_code, b.brand_name
                FROM promoitem_brand pb
                JOIN brand b ON b.brand_id = pb.brand_id
                ORDER BY LOWER(b.brand_code) ASC, b.brand_id ASC
                """, rs -> {
            long pid = rs.getLong("promoitem_id");
            map.computeIfAbsent(pid, k -> new ArrayList<>())
                    .add(new PromoBrandDto(
                            rs.getInt("brand_id"),
                            rs.getString("brand_code"),
                            rs.getString("brand_name")
                    ));
        });
        return map;
    }

    private List<PromoRowDto> queryPromos(String sql, Object[] args) {
        Map<Long, List<PromoBrandDto>> brandsByPromo = loadAllPromoBrands();
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            long promoId = rs.getLong("promoitem_id");
            List<PromoBrandDto> brands = brandsByPromo.getOrDefault(promoId, List.of());
            List<Integer> brandIds = brands.stream().map(PromoBrandDto::brandId).toList();
            Time timeFrom = rs.getTime("valid_time_from");
            Time timeTo = rs.getTime("valid_time_to");
            LocalDateTime startAt = rs.getTimestamp("start_at").toLocalDateTime();
            LocalDateTime endAt = rs.getTimestamp("end_at").toLocalDateTime();
            String sched = rs.getString("schedule_status");
            if (sched == null || sched.isBlank()) {
                sched = computeScheduleStatus(startAt, endAt);
            }
            return new PromoRowDto(
                    promoId,
                    rs.getString("promoitem_code"),
                    rs.getString("promoitem_name"),
                    rs.getString("promoitem_type"),
                    rs.getObject("unit_id") != null ? rs.getInt("unit_id") : null,
                    rs.getString("unit_code"),
                    rs.getString("unit_name"),
                    brandIds,
                    brands,
                    rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                    rs.getString("partner_name"),
                    startAt,
                    endAt,
                    sched,
                    rs.getInt("priority"),
                    rs.getBoolean("is_combinable"),
                    rs.getBigDecimal("min_tx_amount"),
                    rs.getString("item_match_mode"),
                    rs.getBigDecimal("trigger_qty"),
                    rs.getBigDecimal("reward_qty"),
                    rs.getString("discount_type"),
                    rs.getBigDecimal("discount_value"),
                    rs.getBigDecimal("bundle_price"),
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

    static String computeScheduleStatus(LocalDateTime startAt, LocalDateTime endAt) {
        LocalDateTime now = LocalDateTime.now();
        if (endAt != null && endAt.isBefore(now)) {
            return "FINISH";
        }
        if (startAt != null && startAt.isAfter(now)) {
            return "PENDING";
        }
        return "RUNNING";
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
                ORDER BY LOWER(brand_code) ASC, brand_id ASC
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
        UserPromoScope scope = resolveUserPromoScope();
        if (scope.partnerId() != null && !Objects.equals(scope.partnerId(), promo.getPartnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke promo ini");
        }
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty()
                && promo.getUnitId() != null && !scope.allowedUnitIds().contains(promo.getUnitId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke promo unit ini");
        }

        List<PromoBrandDto> brands = jdbcTemplate.query("""
                SELECT b.brand_id, b.brand_code, b.brand_name
                FROM promoitem_brand pb
                JOIN brand b ON b.brand_id = pb.brand_id
                WHERE pb.promoitem_id = ?
                ORDER BY LOWER(b.brand_code) ASC, b.brand_id ASC
                """, (rs, rowNum) -> new PromoBrandDto(
                rs.getInt("brand_id"),
                rs.getString("brand_code"),
                rs.getString("brand_name")
        ), id);

        List<PromoSiteDto> sites = jdbcTemplate.query("""
                SELECT ps.site_id, s.site_code, s.site_name
                FROM promoitem_site ps
                JOIN site s ON s.site_id = ps.site_id
                WHERE ps.promoitem_id = ?
                ORDER BY ps.site_id ASC
                """, (rs, rowNum) -> new PromoSiteDto(
                rs.getInt("site_id"),
                rs.getString("site_code"),
                rs.getString("site_name")
        ), id);

        List<PromoItemDto> items = jdbcTemplate.query("""
                SELECT
                    pi.promoitem_target_id,
                    pi.promoitem_id,
                    pi.target_type,
                    pi.target_code,
                    pi.min_qty,
                    pi.item_role,
                    sk.sku_name,
                    b.brand_name,
                    un.unit_name
                FROM promoitem_target pi
                LEFT JOIN sku sk ON pi.target_type = 'SKU' AND sk.sku_code = pi.target_code
                LEFT JOIN brand b ON pi.target_type = 'BRAND' AND (b.brand_code = pi.target_code OR CAST(b.brand_id AS VARCHAR) = pi.target_code)
                LEFT JOIN unit un ON pi.target_type = 'UNIT' AND (un.unit_code = pi.target_code OR CAST(un.unit_id AS VARCHAR) = pi.target_code)
                WHERE pi.promoitem_id = ?
                ORDER BY pi.item_role DESC, pi.promoitem_target_id ASC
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
                    rs.getLong("promoitem_target_id"),
                    rs.getLong("promoitem_id"),
                    type,
                    code,
                    label,
                    rs.getBigDecimal("min_qty"),
                    rs.getString("item_role")
            );
        }, id);

        List<PromoTierDto> tiers = jdbcTemplate.query("""
                SELECT promoitem_tier_id, promoitem_id, min_qty, customer_tier, discount_type, discount_value
                FROM promoitem_tier
                WHERE promoitem_id = ?
                ORDER BY min_qty ASC, promoitem_tier_id ASC
                """, (rs, rowNum) -> new PromoTierDto(
                rs.getLong("promoitem_tier_id"),
                rs.getLong("promoitem_id"),
                rs.getBigDecimal("min_qty"),
                rs.getString("customer_tier"),
                rs.getString("discount_type"),
                rs.getBigDecimal("discount_value")
        ), id);

        String scheduleStatus = computeScheduleStatus(promo.getStartAt(), promo.getEndAt());
        return new PromoDetailDto(promo, scheduleStatus, brands, sites, items, tiers);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody PromoSaveRequest req) {
        Objects.requireNonNull(req);
        if (req.promoCode() == null || req.promoCode().isBlank()
                || req.promoName() == null || req.promoName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode promo dan nama promo wajib diisi.");
        }
        if (req.startAt() == null || req.endAt() == null || req.endAt().isBefore(req.startAt())) {
            return ResponseEntity.badRequest().body("Periode selesai tidak boleh lebih awal dari periode mulai.");
        }

        List<Integer> brandIds = req.brandIds() != null
                ? req.brandIds().stream().filter(Objects::nonNull).distinct().toList()
                : List.of();

        for (Integer brandId : brandIds) {
            List<BrandScopeRow> rows = jdbcTemplate.query(
                    "SELECT brand_id, unit_id, partner_id FROM brand WHERE brand_id = ?",
                    (rs, r) -> new BrandScopeRow(
                            rs.getInt("brand_id"),
                            rs.getInt("unit_id"),
                            rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null
                    ),
                    brandId
            );
            if (rows.isEmpty()) {
                return ResponseEntity.badRequest().body("Brand yang dipilih tidak valid: #" + brandId);
            }
            BrandScopeRow b = rows.getFirst();
            if (req.unitId() != null && !Objects.equals(b.unitId(), req.unitId())) {
                return ResponseEntity.badRequest().body("Brand yang dipilih tidak termasuk dalam Unit promo tersebut.");
            }
            if (req.partnerId() != null && !Objects.equals(b.partnerId(), req.partnerId())) {
                return ResponseEntity.badRequest().body("Brand yang dipilih tidak termasuk dalam irisan Unit dan Partner promo tersebut.");
            }
        }

        String promoType = (req.promoType() != null && !req.promoType().isBlank())
                ? req.promoType().trim().toUpperCase()
                : "ITEM_DISC";
        boolean isBundle = "BUNDLE".equals(promoType);
        String discountType = (req.discountType() != null && !req.discountType().isBlank())
                ? req.discountType().trim().toUpperCase()
                : (isBundle ? "BUNDLE_PRICE" : "NONE");

        BigDecimal bundlePrice = isBundle ? req.bundlePrice() : null;
        if (isBundle && "BUNDLE_PRICE".equals(discountType)) {
            if (bundlePrice == null || bundlePrice.compareTo(BigDecimal.ZERO) <= 0) {
                return ResponseEntity.badRequest().body("Harga paket bundling wajib diisi lebih dari Rp 0.");
            }
        }

        String itemMatchMode = (req.itemMatchMode() != null && !req.itemMatchMode().isBlank())
                ? req.itemMatchMode().trim().toUpperCase()
                : "MIX_MATCH";
        if (!List.of("MIX_MATCH", "ALL_REQUIRED").contains(itemMatchMode)) {
            return ResponseEntity.badRequest().body("Mode pencocokan item tidak valid (gunakan MIX_MATCH atau ALL_REQUIRED).");
        }

        BigDecimal minTxAmount = req.minTxAmount() != null ? req.minTxAmount() : BigDecimal.ZERO;
        BigDecimal triggerQty = req.triggerQty() != null ? req.triggerQty() : BigDecimal.ONE;
        BigDecimal rewardQty = req.rewardQty() != null ? req.rewardQty() : BigDecimal.ZERO;
        if (triggerQty.compareTo(BigDecimal.ZERO) < 0 || rewardQty.compareTo(BigDecimal.ZERO) < 0) {
            return ResponseEntity.badRequest().body("Kuota Qty Trigger dan Qty Reward tidak boleh bernilai negatif.");
        }
        if ("MIX_MATCH".equals(itemMatchMode)
                && !"TX_DISC".equals(promoType)
                && triggerQty.compareTo(BigDecimal.ZERO) == 0
                && minTxAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return ResponseEntity.badRequest().body("Pada mode Mix & Match, Total Qty Trigger wajib lebih dari 0 (kecuali syarat menggunakan Min. Belanja Transaksi).");
        }

        PromoEntity promo = new PromoEntity();
        Long promoId = req.promoId();
        if (promoId == null) {
            Long nextId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(promoitem_id), 0) + 1 FROM promoitem", Long.class);
            promoId = nextId != null ? nextId : 1L;
        }
        promo.setPromoId(promoId);
        promo.setPromoCode(req.promoCode().trim());
        promo.setPromoName(req.promoName().trim());
        promo.setPromoType(promoType);
        promo.setUnitId(req.unitId());
        promo.setPartnerId(req.partnerId());
        promo.setStartAt(req.startAt());
        promo.setEndAt(req.endAt());
        promo.setPriority(req.priority() != null ? req.priority() : 100);
        promo.setIsCombinable(Boolean.TRUE.equals(req.isCombinable()));
        promo.setMinTxAmount(minTxAmount);
        promo.setItemMatchMode(itemMatchMode);
        promo.setTriggerQty(triggerQty);
        promo.setRewardQty(rewardQty);
        promo.setDiscountType(discountType);
        promo.setDiscountValue("BUNDLE_PRICE".equals(discountType)
                ? BigDecimal.ZERO
                : (req.discountValue() != null ? req.discountValue() : BigDecimal.ZERO));
        promo.setBundlePrice(bundlePrice);
        promo.setMaxDiscountAmount(req.maxDiscountAmount());
        promo.setValidDays((req.validDays() != null && !req.validDays().isBlank()) ? req.validDays().trim() : null);
        promo.setValidTimeFrom(req.validTimeFrom());
        promo.setValidTimeTo(req.validTimeTo());
        promo.setIsActive(req.isActive() == null || req.isActive());
        promo.setSyncVersion(nextPromoSyncVersion());

        try {
            PromoEntity saved = promoRepository.save(promo);
            promoRepository.flush();

            jdbcTemplate.update("DELETE FROM promoitem_brand WHERE promoitem_id = ?", promoId);
            for (Integer brandId : brandIds) {
                jdbcTemplate.update("INSERT INTO promoitem_brand (promoitem_id, brand_id) VALUES (?, ?)", promoId, brandId);
            }

            if (req.siteIds() != null) {
                applySitesInternal(saved, brandIds, req.siteIds());
            }
            if (req.items() != null) {
                replaceItemsInternal(saved, brandIds, req.items());
            }
            if (req.tiers() != null) {
                replaceTiersInternal(promoId, req.tiers());
            }

            return ResponseEntity.ok(saved);
        } catch (ResponseStatusException ex) {
            return ResponseEntity.status(ex.getStatusCode()).body(ex.getReason());
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode promo sudah digunakan atau referensi Unit/Brand/Partner tidak valid.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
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

    private List<Integer> loadPromoBrandIds(Long promoId) {
        return jdbcTemplate.query(
                "SELECT brand_id FROM promoitem_brand WHERE promoitem_id = ? ORDER BY brand_id ASC",
                (rs, r) -> rs.getInt("brand_id"),
                promoId
        );
    }

    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public PromoItemDto addItem(@PathVariable Long id, @RequestBody PromoItemRequest req) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        List<Integer> promoBrandIds = loadPromoBrandIds(id);
        PromoItemDto added = insertSingleItem(promo, promoBrandIds, req);
        bumpPromoSyncVersion(id);
        return added;
    }

    private void replaceItemsInternal(PromoEntity promo, List<Integer> promoBrandIds, List<PromoItemRequest> items) {
        jdbcTemplate.update("DELETE FROM promoitem_target WHERE promoitem_id = ?", promo.getPromoId());
        for (PromoItemRequest itemReq : items) {
            if (itemReq != null) {
                insertSingleItem(promo, promoBrandIds, itemReq);
            }
        }
    }

    private PromoItemDto insertSingleItem(PromoEntity promo, List<Integer> promoBrandIds, PromoItemRequest req) {
        if (req.targetType() == null || req.targetCode() == null || req.targetCode().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target tipe dan kode wajib diisi");
        }
        String type = req.targetType().trim().toUpperCase();
        if (!List.of("UNIT", "BRAND", "CATEGORY", "SKU").contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target tipe tidak valid");
        }
        String code = req.targetCode().trim();
        validateItemAgainstPromoScope(promo, promoBrandIds, type, code);

        String role = (req.itemRole() != null && !req.itemRole().isBlank()) ? req.itemRole().trim().toUpperCase() : "TRIGGER";
        if (!List.of("TRIGGER", "REWARD").contains(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Peran item tidak valid");
        }
        BigDecimal minQty = (req.minQty() != null && req.minQty().compareTo(BigDecimal.ZERO) > 0)
                ? req.minQty()
                : BigDecimal.ONE;

        Long nextItemId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(promoitem_target_id), 0) + 1 FROM promoitem_target", Long.class);
        long itemId = nextItemId != null ? nextItemId : 1L;

        jdbcTemplate.update("""
                INSERT INTO promoitem_target (promoitem_target_id, promoitem_id, target_type, target_code, min_qty, item_role)
                VALUES (?, ?, ?, ?, ?, ?)
                """, itemId, promo.getPromoId(), type, code, minQty, role);
        return new PromoItemDto(itemId, promo.getPromoId(), type, code, code, minQty, role);
    }

    private void validateItemAgainstPromoScope(
            PromoEntity promo,
            List<Integer> promoBrandIds,
            String type,
            String code
    ) {
        if ("UNIT".equals(type)) {
            if (!promoBrandIds.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Promo ini dibatasi untuk Brand spesifik, tidak dapat menargetkan seluruh Unit.");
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
                if (!promoBrandIds.isEmpty() && !promoBrandIds.contains(b.brandId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Brand target tidak termasuk dalam cakupan Brand promo yang dipilih.");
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
                if (!promoBrandIds.isEmpty() && !promoBrandIds.contains(sc.brandId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "SKU bukan berasal dari cakupan Brand promo yang dipilih.");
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
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public void deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        int deleted = jdbcTemplate.update(
                "DELETE FROM promoitem_target WHERE promoitem_id = ? AND promoitem_target_id = ?",
                id, itemId
        );
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item promo tidak ditemukan");
        }
        bumpPromoSyncVersion(id);
    }

    @PutMapping("/{id}/sites")
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public List<Integer> updateSites(@PathVariable Long id, @RequestBody PromoSitesRequest req) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        List<Integer> promoBrandIds = loadPromoBrandIds(id);
        List<Integer> savedSites = applySitesInternal(promo, promoBrandIds, req.siteIds());
        bumpPromoSyncVersion(id);
        return savedSites;
    }

    private List<Integer> applySitesInternal(PromoEntity promo, List<Integer> promoBrandIds, List<Integer> rawSiteIds) {
        List<Integer> siteIds = rawSiteIds != null
                ? rawSiteIds.stream().filter(Objects::nonNull).distinct().toList()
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
            if (!promoBrandIds.isEmpty()) {
                List<Integer> siteBrands = jdbcTemplate.query(
                        "SELECT brand_id FROM site_brand WHERE site_id = ?",
                        (rs, r) -> rs.getInt("brand_id"),
                        siteId
                );
                if (!siteBrands.isEmpty() && siteBrands.stream().noneMatch(promoBrandIds::contains)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Cabang yang dipilih tidak menjual satu pun Brand dari promo ini.");
                }
            }
        }
        jdbcTemplate.update("DELETE FROM promoitem_site WHERE promoitem_id = ?", promo.getPromoId());
        for (Integer siteId : siteIds) {
            jdbcTemplate.update("INSERT INTO promoitem_site (promoitem_id, site_id) VALUES (?, ?)", promo.getPromoId(), siteId);
        }
        return siteIds;
    }

    @PostMapping("/{id}/tiers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public PromoTierDto addTier(@PathVariable Long id, @RequestBody PromoTierRequest req) {
        ensurePromoExists(id);
        PromoTierDto added = insertSingleTier(id, req);
        bumpPromoSyncVersion(id);
        return added;
    }

    private void replaceTiersInternal(Long promoId, List<PromoTierRequest> tiers) {
        jdbcTemplate.update("DELETE FROM promoitem_tier WHERE promoitem_id = ?", promoId);
        for (PromoTierRequest tierReq : tiers) {
            if (tierReq != null) {
                insertSingleTier(promoId, tierReq);
            }
        }
    }

    private PromoTierDto insertSingleTier(Long promoId, PromoTierRequest req) {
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

        Long nextTierId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(promoitem_tier_id), 0) + 1 FROM promoitem_tier", Long.class);
        long tierId = nextTierId != null ? nextTierId : 1L;

        jdbcTemplate.update("""
                INSERT INTO promoitem_tier (promoitem_tier_id, promoitem_id, min_qty, customer_tier, discount_type, discount_value)
                VALUES (?, ?, ?, ?, ?, ?)
                """, tierId, promoId, minQty, customerTier, discountType, discountValue);
        return new PromoTierDto(tierId, promoId, minQty, customerTier, discountType, discountValue);
    }

    @DeleteMapping("/{id}/tiers/{tierId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public void deleteTier(@PathVariable Long id, @PathVariable Long tierId) {
        int deleted = jdbcTemplate.update(
                "DELETE FROM promoitem_tier WHERE promoitem_id = ? AND promoitem_tier_id = ?",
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
        Long next = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM promoitem", Long.class);
        return next != null ? next : 1L;
    }

    private void bumpPromoSyncVersion(Long promoId) {
        long next = nextPromoSyncVersion();
        jdbcTemplate.update("UPDATE promoitem SET sync_version = ? WHERE promoitem_id = ?", next, promoId);
    }

    record BrandScopeRow(Integer brandId, Integer unitId, Integer partnerId) {}

    public record PromoBrandDto(Integer brandId, String brandCode, String brandName) {}

    public record PromoRowDto(
            Long promoId,
            String promoCode,
            String promoName,
            String promoType,
            Integer unitId,
            String unitCode,
            String unitName,
            List<Integer> brandIds,
            List<PromoBrandDto> brands,
            Integer partnerId,
            String partnerName,
            LocalDateTime startAt,
            LocalDateTime endAt,
            String scheduleStatus,
            Integer priority,
            boolean isCombinable,
            BigDecimal minTxAmount,
            String itemMatchMode,
            BigDecimal triggerQty,
            BigDecimal rewardQty,
            String discountType,
            BigDecimal discountValue,
            BigDecimal bundlePrice,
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
            String scheduleStatus,
            List<PromoBrandDto> brands,
            List<PromoSiteDto> sites,
            List<PromoItemDto> items,
            List<PromoTierDto> tiers
    ) {}

    public record PromoSaveRequest(
            Long promoId,
            String promoCode,
            String promoName,
            String promoType,
            Integer unitId,
            Integer partnerId,
            List<Integer> brandIds,
            LocalDateTime startAt,
            LocalDateTime endAt,
            Integer priority,
            Boolean isCombinable,
            BigDecimal minTxAmount,
            String itemMatchMode,
            BigDecimal triggerQty,
            BigDecimal rewardQty,
            String discountType,
            BigDecimal discountValue,
            BigDecimal bundlePrice,
            BigDecimal maxDiscountAmount,
            String validDays,
            LocalTime validTimeFrom,
            LocalTime validTimeTo,
            Boolean isActive,
            List<Integer> siteIds,
            List<PromoItemRequest> items,
            List<PromoTierRequest> tiers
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
