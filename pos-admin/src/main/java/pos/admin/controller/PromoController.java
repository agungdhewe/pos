package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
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

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private static final List<String> LOCKED_STATUSES = List.of("REQUESTED", "APPROVED", "REJECTED");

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
                    WHEN p.approval_status = 'APPROVED' AND p.is_active = TRUE THEN 'RUNNING'
                    ELSE 'NOT_RUNNING'
                END AS schedule_status,
                p.priority,
                p.is_combinable,
                p.min_tx_amount,
                p.item_match_mode,
                p.trigger_qty,
                p.reward_qty,
                p.discount_type,
                p.discount_value,
                p.discount_value_2,
                p.bundle_price,
                p.max_discount_amount,
                p.valid_days,
                p.valid_time_from,
                p.valid_time_to,
                p.sync_version,
                p.is_active,
                p.approval_status,
                p.created_by,
                p.requested_by,
                req_u.username AS requested_by_name,
                p.requested_at,
                p.approved_by,
                app_u.username AS approved_by_name,
                p.approved_at,
                p.approval_note,
                p.cost_bearer,
                p.company_share_pct,
                p.partner_share_pct,
                p.bank_share_pct,
                p.funding_bank_note,
                p.is_multiple,
                p.max_multiple_per_tx,
                p.reward_apply_mode,
                p.max_usage_total,
                p.max_usage_per_site,
                p.max_usage_per_member,
                p.max_usage_per_tx,
                p.stack_mode,
                p.stack_group,
                p.is_urgent,
                p.urgent_reason,
                COALESCE(ic.item_count, 0) AS item_count,
                COALESCE(sc.site_count, 0) AS site_count,
                COALESCE(tc.tier_count, 0) AS tier_count,
                COALESCE(pc.payment_count, 0) AS payment_count,
                COALESCE(cc.channel_count, 0) AS channel_count
            FROM promoitem p
            LEFT JOIN unit u ON u.unit_id = p.unit_id
            LEFT JOIN partner prt ON prt.partner_id = p.partner_id
            LEFT JOIN "user" req_u ON req_u.user_id = p.requested_by
            LEFT JOIN "user" app_u ON app_u.user_id = p.approved_by
            LEFT JOIN (SELECT promoitem_id, COUNT(*) AS item_count FROM promoitem_target GROUP BY promoitem_id) ic ON ic.promoitem_id = p.promoitem_id
            LEFT JOIN (SELECT promoitem_id, COUNT(*) AS site_count FROM promoitem_site GROUP BY promoitem_id) sc ON sc.promoitem_id = p.promoitem_id
            LEFT JOIN (SELECT promoitem_id, COUNT(*) AS tier_count FROM promoitem_tier GROUP BY promoitem_id) tc ON tc.promoitem_id = p.promoitem_id
            LEFT JOIN (SELECT promoitem_id, COUNT(*) AS payment_count FROM promoitem_payment GROUP BY promoitem_id) pc ON pc.promoitem_id = p.promoitem_id
            LEFT JOIN (SELECT promoitem_id, COUNT(*) AS channel_count FROM promoitem_channel GROUP BY promoitem_id) cc ON cc.promoitem_id = p.promoitem_id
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

    @Value("${promo.min-lead-days:0}")
    private int minLeadDays = 0;

    public PromoController(PromoRepository promoRepository, JdbcTemplate jdbcTemplate) {
        this.promoRepository = promoRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    void setMinLeadDays(int minLeadDays) {
        this.minLeadDays = minLeadDays;
    }

    public List<PromoRowDto> findAll(
            String q,
            Integer unitId,
            Integer brandId,
            Integer partnerId,
            String promoType,
            String scheduleStatus,
            Boolean isActive
    ) {
        return findAll(q, unitId, brandId, partnerId, promoType, scheduleStatus, null, isActive);
    }

    @GetMapping
    public List<PromoRowDto> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer brandId,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String promoType,
            @RequestParam(required = false) String scheduleStatus,
            @RequestParam(required = false) String approvalStatus,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(q, unitId, brandId, partnerId, promoType, scheduleStatus, approvalStatus, isActive, params);
        return queryPromos(
                BASE_PROMO_LIST_SQL + filterSql + PROMO_ORDER_BY_SQL,
                params.toArray()
        );
    }

    public PageResponse<PromoRowDto> findPaged(
            String q,
            Integer unitId,
            Integer brandId,
            Integer partnerId,
            String promoType,
            String scheduleStatus,
            Boolean isActive,
            int page,
            int size
    ) {
        return findPaged(q, unitId, brandId, partnerId, promoType, scheduleStatus, null, isActive, page, size);
    }

    @GetMapping(params = "page")
    public PageResponse<PromoRowDto> findPaged(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer brandId,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String promoType,
            @RequestParam(required = false) String scheduleStatus,
            @RequestParam(required = false) String approvalStatus,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(q, unitId, brandId, partnerId, promoType, scheduleStatus, approvalStatus, isActive, filterParams);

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
            String approvalStatus,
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
            sql.append("""
                     AND EXISTS (
                        SELECT 1 FROM promoitem_target pt
                        JOIN brand br ON br.brand_id = ?
                        WHERE pt.promoitem_id = p.promoitem_id
                          AND pt.target_type = 'BRAND'
                          AND (UPPER(pt.target_code) = UPPER(br.brand_code) OR pt.target_code = CAST(br.brand_id AS VARCHAR))
                    )""");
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
                case "RUNNING" -> sql.append(" AND p.start_at <= CURRENT_TIMESTAMP AND p.end_at >= CURRENT_TIMESTAMP AND p.approval_status = 'APPROVED' AND p.is_active = TRUE");
                case "NOT_RUNNING" -> sql.append(" AND p.start_at <= CURRENT_TIMESTAMP AND p.end_at >= CURRENT_TIMESTAMP AND (p.approval_status <> 'APPROVED' OR p.is_active = FALSE)");
                case "PENDING" -> sql.append(" AND p.start_at > CURRENT_TIMESTAMP");
                case "FINISH" -> sql.append(" AND p.end_at < CURRENT_TIMESTAMP");
                default -> { }
            }
        }
        if (approvalStatus != null && !approvalStatus.isBlank()) {
            sql.append(" AND p.approval_status = ?");
            params.add(approvalStatus.trim().toUpperCase());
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

    private record UserPromoScope(Long userId, String roleCode, Integer partnerId, List<Integer> allowedUnitIds) {}

    private UserPromoScope resolveUserPromoScope() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || auth.getName().isBlank()) {
            return new UserPromoScope(null, null, null, List.of());
        }
        List<UserScopeHeader> userRows = jdbcTemplate.query(
                """
                SELECT u.user_id, r.role_code, u.partner_id
                FROM "user" u
                JOIN role r ON r.role_id = u.role_id
                WHERE LOWER(u.username) = LOWER(?)
                """,
                (rs, rowNum) -> new UserScopeHeader(
                        rs.getLong("user_id"),
                        rs.getString("role_code"),
                        rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null
                ),
                auth.getName()
        );
        Long userId = userRows.isEmpty() ? null : userRows.getFirst().userId();
        String roleCode = userRows.isEmpty() ? null : userRows.getFirst().roleCode();
        Integer partnerId = userRows.isEmpty() ? null : userRows.getFirst().partnerId();
        if (roleCode == null && auth.getAuthorities() != null) {
            roleCode = auth.getAuthorities().stream()
                    .map(a -> a.getAuthority().replaceFirst("^ROLE_", ""))
                    .findFirst()
                    .orElse(null);
        }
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
        return new UserPromoScope(userId, roleCode, partnerId, unitIds);
    }

    record UserScopeHeader(Long userId, String roleCode, Integer partnerId) {}

    private void assertCanAccessPromo(UserPromoScope scope, PromoEntity promo) {
        if (scope.partnerId() != null && !Objects.equals(scope.partnerId(), promo.getPartnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke promo ini");
        }
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty()
                && promo.getUnitId() != null && !scope.allowedUnitIds().contains(promo.getUnitId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke promo unit ini");
        }
    }

    private void assertPromoUnlocked(PromoEntity promo) {
        String st = promo.getApprovalStatus() != null ? promo.getApprovalStatus().toUpperCase() : "DRAFT";
        if (LOCKED_STATUSES.contains(st)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Promo dengan status " + st + " terkunci dan tidak dapat diubah atau dihapus.");
        }
    }

    private Map<Long, List<PromoBrandDto>> loadAllPromoBrands() {
        Map<Long, List<PromoBrandDto>> map = new HashMap<>();
        jdbcTemplate.query("""
                SELECT pt.promoitem_id, b.brand_id, b.brand_code, b.brand_name
                FROM promoitem_target pt
                JOIN brand b ON (UPPER(b.brand_code) = UPPER(pt.target_code) OR CAST(b.brand_id AS VARCHAR) = pt.target_code)
                WHERE pt.target_type = 'BRAND' AND pt.item_role = 'TRIGGER'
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

    private Map<Long, List<PromoSiteDto>> loadAllPromoSites() {
        Map<Long, List<PromoSiteDto>> map = new HashMap<>();
        jdbcTemplate.query("""
                SELECT ps.promoitem_id, s.site_id, s.site_code, s.site_name
                FROM promoitem_site ps
                JOIN site s ON s.site_id = ps.site_id
                ORDER BY LOWER(s.site_code) ASC, s.site_id ASC
                """, rs -> {
            long pid = rs.getLong("promoitem_id");
            map.computeIfAbsent(pid, k -> new ArrayList<>())
                    .add(new PromoSiteDto(
                            rs.getInt("site_id"),
                            rs.getString("site_code"),
                            rs.getString("site_name")
                    ));
        });
        return map;
    }

    private List<PromoRowDto> queryPromos(String sql, Object[] args) {
        Map<Long, List<PromoBrandDto>> brandsByPromo = loadAllPromoBrands();
        Map<Long, List<PromoSiteDto>> sitesByPromo = loadAllPromoSites();
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            long promoId = rs.getLong("promoitem_id");
            List<PromoBrandDto> brands = brandsByPromo.getOrDefault(promoId, List.of());
            List<Integer> brandIds = brands.stream().map(PromoBrandDto::brandId).toList();
            List<PromoSiteDto> sites = sitesByPromo.getOrDefault(promoId, List.of());
            Time timeFrom = rs.getTime("valid_time_from");
            Time timeTo = rs.getTime("valid_time_to");
            LocalDateTime startAt = rs.getTimestamp("start_at").toLocalDateTime();
            LocalDateTime endAt = rs.getTimestamp("end_at").toLocalDateTime();
            Timestamp reqAtTs = rs.getTimestamp("requested_at");
            Timestamp appAtTs = rs.getTimestamp("approved_at");
            String approvalStatus = rs.getString("approval_status");
            if (approvalStatus == null || approvalStatus.isBlank()) {
                approvalStatus = "DRAFT";
            }
            boolean isActive = rs.getBoolean("is_active");
            String sched = rs.getString("schedule_status");
            if (sched == null || sched.isBlank()) {
                sched = computeScheduleStatus(startAt, endAt, approvalStatus, isActive);
            }
            boolean isRequested = LOCKED_STATUSES.contains(approvalStatus);
            boolean isApproved = "APPROVED".equals(approvalStatus);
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
                    rs.getBigDecimal("discount_value_2"),
                    rs.getBigDecimal("bundle_price"),
                    rs.getBigDecimal("max_discount_amount"),
                    rs.getString("valid_days"),
                    timeFrom != null ? timeFrom.toLocalTime() : null,
                    timeTo != null ? timeTo.toLocalTime() : null,
                    rs.getLong("sync_version"),
                    isActive,
                    approvalStatus,
                    isRequested,
                    isApproved,
                    rs.getObject("created_by") != null ? rs.getLong("created_by") : null,
                    rs.getObject("requested_by") != null ? rs.getLong("requested_by") : null,
                    rs.getString("requested_by_name"),
                    reqAtTs != null ? reqAtTs.toLocalDateTime() : null,
                    rs.getObject("approved_by") != null ? rs.getLong("approved_by") : null,
                    rs.getString("approved_by_name"),
                    appAtTs != null ? appAtTs.toLocalDateTime() : null,
                    rs.getString("approval_note"),
                    rs.getString("cost_bearer"),
                    rs.getBigDecimal("company_share_pct"),
                    rs.getBigDecimal("partner_share_pct"),
                    rs.getBigDecimal("bank_share_pct"),
                    rs.getString("funding_bank_note"),
                    rs.getBoolean("is_multiple"),
                    rs.getObject("max_multiple_per_tx") != null ? rs.getShort("max_multiple_per_tx") : null,
                    rs.getString("reward_apply_mode"),
                    rs.getObject("max_usage_total") != null ? rs.getInt("max_usage_total") : null,
                    rs.getObject("max_usage_per_site") != null ? rs.getInt("max_usage_per_site") : null,
                    rs.getObject("max_usage_per_member") != null ? rs.getInt("max_usage_per_member") : null,
                    rs.getObject("max_usage_per_tx") != null ? rs.getInt("max_usage_per_tx") : null,
                    rs.getString("stack_mode"),
                    rs.getString("stack_group"),
                    rs.getBoolean("is_urgent"),
                    rs.getString("urgent_reason"),
                    rs.getLong("item_count"),
                    rs.getLong("site_count"),
                    rs.getLong("tier_count"),
                    rs.getLong("payment_count"),
                    rs.getLong("channel_count"),
                    sites
            );
        }, args);
    }

    static String computeScheduleStatus(LocalDateTime startAt, LocalDateTime endAt, String approvalStatus, Boolean isActive) {
        LocalDateTime now = LocalDateTime.now();
        if (endAt != null && endAt.isBefore(now)) {
            return "FINISH";
        }
        if (startAt != null && startAt.isAfter(now)) {
            return "PENDING";
        }
        if ("APPROVED".equalsIgnoreCase(approvalStatus) && Boolean.TRUE.equals(isActive)) {
            return "RUNNING";
        }
        return "NOT_RUNNING";
    }

    @GetMapping("/target-options")
    public PromoTargetOptionsDto getTargetOptions() {
        UserPromoScope scope = resolveUserPromoScope();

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
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty()) {
            units = units.stream().filter(u -> scope.allowedUnitIds().contains(u.unitId())).toList();
        }

        List<PartnerOptionDto> partners = jdbcTemplate.query("""
                SELECT partner_id, partner_name, is_active
                FROM partner
                ORDER BY LOWER(partner_name) ASC, partner_id ASC
                """, (rs, rowNum) -> new PartnerOptionDto(
                rs.getInt("partner_id"),
                rs.getString("partner_name"),
                rs.getBoolean("is_active")
        ));
        if (scope.partnerId() != null) {
            partners = partners.stream().filter(p -> Objects.equals(p.partnerId(), scope.partnerId())).toList();
        }

        List<SkuOptionDto> skus = jdbcTemplate.query("""
                SELECT s.sku_id, s.sku_code, s.sku_name, s.orictg, s.origro, s.sea_id, s.product_code,
                       s.brand_id, b.brand_code, b.unit_id,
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
                rs.getString("origro"),
                rs.getObject("sea_id") != null ? rs.getShort("sea_id") : null,
                rs.getString("product_code"),
                rs.getObject("brand_id") != null ? rs.getInt("brand_id") : null,
                rs.getString("brand_code"),
                rs.getObject("unit_id") != null ? rs.getInt("unit_id") : null,
                rs.getBoolean("is_consignment"),
                rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                rs.getString("partner_name"),
                rs.getBigDecimal("sellprice")
        ));
        if (scope.partnerId() != null) {
            skus = skus.stream().filter(s -> Objects.equals(s.partnerId(), scope.partnerId())).toList();
        }
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty()) {
            skus = skus.stream().filter(s -> s.unitId() == null || scope.allowedUnitIds().contains(s.unitId())).toList();
        }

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
        if (scope.partnerId() != null) {
            brands = brands.stream().filter(b -> Objects.equals(b.partnerId(), scope.partnerId())).toList();
        }
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty()) {
            brands = brands.stream().filter(b -> scope.allowedUnitIds().contains(b.unitId())).toList();
        }

        List<CategoryOptionDto> categoryOptions = jdbcTemplate.query("""
                SELECT c.ctg_id, c.ctg_code, c.ctg_name, c.gro_id, g.gro_name
                FROM ctg c
                JOIN gro g ON g.gro_id = c.gro_id
                WHERE c.is_active = TRUE
                ORDER BY c.ctg_code ASC
                """, (rs, rowNum) -> new CategoryOptionDto(
                rs.getInt("ctg_id"),
                rs.getString("ctg_code"),
                rs.getString("ctg_name"),
                rs.getInt("gro_id"),
                rs.getString("gro_name")
        ));
        List<String> categories = categoryOptions.stream().map(CategoryOptionDto::ctgCode).toList();

        List<GroupOptionDto> groupOptions = jdbcTemplate.query("""
                SELECT gro_id, gro_name, gro_descr
                FROM gro
                ORDER BY gro_name ASC
                """, (rs, rowNum) -> new GroupOptionDto(
                rs.getInt("gro_id"),
                rs.getString("gro_name"),
                rs.getString("gro_descr")
        ));
        List<String> groups = groupOptions.stream().map(GroupOptionDto::groName).toList();

        List<SeasonOptionDto> seasonOptions = jdbcTemplate.query("""
                SELECT sea_id, sea_code, sea_name, sea_year, seagroup
                FROM sea
                WHERE is_active = TRUE
                ORDER BY sea_id DESC
                """, (rs, rowNum) -> new SeasonOptionDto(
                rs.getShort("sea_id"),
                rs.getString("sea_code"),
                rs.getString("sea_name"),
                rs.getShort("sea_year"),
                rs.getString("seagroup")
        ));
        List<String> seasons = seasonOptions.stream().map(SeasonOptionDto::seaCode).toList();

        List<String> products = jdbcTemplate.query("""
                SELECT DISTINCT product_code
                FROM sku
                WHERE product_code IS NOT NULL AND TRIM(product_code) <> ''
                ORDER BY product_code ASC
                """, (rs, rowNum) -> rs.getString("product_code"));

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

        List<PaymentMethodOptionDto> paymentMethods = jdbcTemplate.query("""
                SELECT paymentmethod_id, paymentmethod_code, paymentmethod_name
                FROM paymentmethod
                WHERE is_active = TRUE
                ORDER BY paymentmethod_id ASC
                """, (rs, rowNum) -> new PaymentMethodOptionDto(
                rs.getInt("paymentmethod_id"),
                rs.getString("paymentmethod_code"),
                rs.getString("paymentmethod_name")
        ));

        List<BinsetOptionDto> binsets = jdbcTemplate.query("""
                SELECT binset_id, binset_name
                FROM binset
                WHERE is_active = TRUE
                ORDER BY binset_id ASC
                """, (rs, rowNum) -> new BinsetOptionDto(
                rs.getInt("binset_id"),
                rs.getString("binset_name")
        ));

        List<ChannelOptionDto> channels = jdbcTemplate.query("""
                SELECT channel_id, channel_code, channel_name
                FROM channel
                ORDER BY channel_id ASC
                """, (rs, rowNum) -> new ChannelOptionDto(
                rs.getInt("channel_id"),
                rs.getString("channel_code"),
                rs.getString("channel_name")
        ));

        return new PromoTargetOptionsDto(
                units, partners, skus, brands, categories, sites,
                groups, seasons, products, paymentMethods, binsets, channels,
                categoryOptions, groupOptions, seasonOptions
        );
    }

    @GetMapping("/{id}/details")
    public PromoDetailDto getDetails(@PathVariable Long id) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        UserPromoScope scope = resolveUserPromoScope();
        assertCanAccessPromo(scope, promo);

        List<PromoBrandDto> brands = jdbcTemplate.query("""
                SELECT b.brand_id, b.brand_code, b.brand_name
                FROM promoitem_target pt
                JOIN brand b ON (UPPER(b.brand_code) = UPPER(pt.target_code) OR CAST(b.brand_id AS VARCHAR) = pt.target_code)
                WHERE pt.promoitem_id = ? AND pt.target_type = 'BRAND' AND pt.item_role = 'TRIGGER'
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
                    un.unit_name,
                    ct.ctg_name,
                    gr.gro_name,
                    se.sea_code,
                    se.sea_name
                FROM promoitem_target pi
                LEFT JOIN sku sk ON pi.target_type = 'SKU' AND sk.sku_code = pi.target_code
                LEFT JOIN brand b ON pi.target_type = 'BRAND' AND (b.brand_code = pi.target_code OR CAST(b.brand_id AS VARCHAR) = pi.target_code)
                LEFT JOIN ctg ct ON pi.target_type = 'CATEGORY' AND (CAST(ct.ctg_id AS VARCHAR) = pi.target_code OR ct.ctg_code = pi.target_code)
                LEFT JOIN gro gr ON pi.target_type = 'GROUP' AND (CAST(gr.gro_id AS VARCHAR) = pi.target_code OR gr.gro_name = pi.target_code)
                LEFT JOIN sea se ON pi.target_type = 'SEASON' AND (CAST(se.sea_id AS VARCHAR) = pi.target_code OR se.sea_code = pi.target_code)
                WHERE pi.promoitem_id = ?
                ORDER BY pi.item_role DESC, pi.promoitem_target_id ASC
                """, (rs, rowNum) -> {
            String type = rs.getString("target_type");
            String code = rs.getString("target_code");
            String label = switch (type) {
                case "SKU" -> rs.getString("sku_name") != null ? rs.getString("sku_name") : code;
                case "BRAND" -> rs.getString("brand_name") != null ? rs.getString("brand_name") : code;
                case "GROUP" -> rs.getString("gro_name") != null ? rs.getString("gro_name") : ("Grup " + code);
                case "SEASON" -> rs.getString("sea_name") != null ? (rs.getString("sea_code") + " — " + rs.getString("sea_name")) : ("Season " + code);
                case "PRODUCT" -> "Produk " + code;
                default -> rs.getString("ctg_name") != null ? rs.getString("ctg_name") : ("Kategori " + code);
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
                SELECT promoitem_tier_id, promoitem_id, min_qty, min_amount, customer_tier, discount_type, discount_value
                FROM promoitem_tier
                WHERE promoitem_id = ?
                ORDER BY min_qty ASC, promoitem_tier_id ASC
                """, (rs, rowNum) -> new PromoTierDto(
                rs.getLong("promoitem_tier_id"),
                rs.getLong("promoitem_id"),
                rs.getBigDecimal("min_qty"),
                rs.getBigDecimal("min_amount"),
                rs.getString("customer_tier"),
                rs.getString("discount_type"),
                rs.getBigDecimal("discount_value")
        ), id);

        List<PromoPaymentDto> payments = jdbcTemplate.query("""
                SELECT pp.promoitem_payment_id, pp.promoitem_id, pp.paymentmethod_id, pm.paymentmethod_code, pm.paymentmethod_name,
                       pp.binset_id, bs.binset_name
                FROM promoitem_payment pp
                JOIN paymentmethod pm ON pm.paymentmethod_id = pp.paymentmethod_id
                LEFT JOIN binset bs ON bs.binset_id = pp.binset_id
                WHERE pp.promoitem_id = ?
                ORDER BY pp.promoitem_payment_id ASC
                """, (rs, rowNum) -> new PromoPaymentDto(
                rs.getLong("promoitem_payment_id"),
                rs.getLong("promoitem_id"),
                rs.getInt("paymentmethod_id"),
                rs.getString("paymentmethod_code"),
                rs.getString("paymentmethod_name"),
                rs.getObject("binset_id") != null ? rs.getInt("binset_id") : null,
                rs.getString("binset_name")
        ), id);

        List<PromoChannelDto> channels = jdbcTemplate.query("""
                SELECT pc.promoitem_channel_id, pc.promoitem_id, pc.channel_id, c.channel_code, c.channel_name
                FROM promoitem_channel pc
                JOIN channel c ON c.channel_id = pc.channel_id
                WHERE pc.promoitem_id = ?
                ORDER BY pc.promoitem_channel_id ASC
                """, (rs, rowNum) -> new PromoChannelDto(
                rs.getLong("promoitem_channel_id"),
                rs.getLong("promoitem_id"),
                rs.getInt("channel_id"),
                rs.getString("channel_code"),
                rs.getString("channel_name")
        ), id);

        String requestedByName = lookupUsername(promo.getRequestedBy());
        String approvedByName = lookupUsername(promo.getApprovedBy());
        String createdByName = lookupUsername(promo.getCreatedBy());
        String scheduleStatus = computeScheduleStatus(promo.getStartAt(), promo.getEndAt(), promo.getApprovalStatus(), promo.getIsActive());

        return new PromoDetailDto(
                promo, scheduleStatus, brands, sites, items, tiers,
                payments, channels, createdByName, requestedByName, approvedByName
        );
    }

    private String lookupUsername(Long userId) {
        if (userId == null) return null;
        List<String> rows = jdbcTemplate.query(
                "SELECT username FROM \"user\" WHERE user_id = ?",
                (rs, r) -> rs.getString("username"),
                userId
        );
        return rows.isEmpty() ? null : rows.getFirst();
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

        UserPromoScope scope = resolveUserPromoScope();
        PromoEntity existing = null;
        if (req.promoId() != null) {
            existing = promoRepository.findById(req.promoId()).orElse(null);
            if (existing != null) {
                assertCanAccessPromo(scope, existing);
                assertPromoUnlocked(existing);
            }
        }
        if (scope.partnerId() != null && req.partnerId() != null && !Objects.equals(scope.partnerId(), req.partnerId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Partner tidak boleh berbeda dari akun Anda.");
        }

        boolean isUrgent = Boolean.TRUE.equals(req.isUrgent());
        String urgentReason = (req.urgentReason() != null && !req.urgentReason().isBlank()) ? req.urgentReason().trim() : null;
        if (isUrgent && urgentReason == null) {
            return ResponseEntity.badRequest().body("Alasan urgent wajib diisi apabila promo melewati batas lead time H-n.");
        }
        if (!isUrgent && minLeadDays > 0 && req.startAt().toLocalDate().isBefore(LocalDate.now().plusDays(minLeadDays))) {
            return ResponseEntity.badRequest().body("Tanggal mulai promo minimal H-" + minLeadDays + " dari hari ini (atau aktifkan Urgent Bypass dengan alasan).");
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

        BigDecimal discountValue2 = req.discountValue2() != null ? req.discountValue2() : BigDecimal.ZERO;
        if (discountValue2.compareTo(BigDecimal.ZERO) < 0) {
            return ResponseEntity.badRequest().body("Diskon bertingkat kedua tidak boleh negatif.");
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

        CostShareResult costShare = validateAndNormalizeCostShare(req);
        if (costShare.errorMessage() != null) {
            return ResponseEntity.badRequest().body(costShare.errorMessage());
        }

        String rewardApplyMode = (req.rewardApplyMode() != null && !req.rewardApplyMode().isBlank())
                ? req.rewardApplyMode().trim().toUpperCase()
                : "CHEAPEST";
        if (!List.of("CHEAPEST", "MOST_EXPENSIVE", "FIXED_REWARD").contains(rewardApplyMode)) {
            return ResponseEntity.badRequest().body("Mode penerapan reward tidak valid.");
        }

        String stackMode = (req.stackMode() != null && !req.stackMode().isBlank())
                ? req.stackMode().trim().toUpperCase()
                : "EXCLUSIVE";
        if (!List.of("EXCLUSIVE", "STACKABLE", "PRIORITY_GROUP").contains(stackMode)) {
            return ResponseEntity.badRequest().body("Mode stacking promo tidak valid.");
        }

        PromoEntity promo = existing != null ? existing : new PromoEntity();
        Long promoId = req.promoId();
        if (promoId == null) {
            Long nextId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(promoitem_id), 0) + 1 FROM promoitem", Long.class);
            promoId = nextId != null ? nextId : 1L;
            promo.setApprovalStatus("DRAFT");
            promo.setCreatedBy(scope.userId());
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
        promo.setDiscountValue2("RATE".equals(discountType) ? discountValue2 : BigDecimal.ZERO);
        promo.setBundlePrice(bundlePrice);
        promo.setMaxDiscountAmount(req.maxDiscountAmount());
        promo.setValidDays((req.validDays() != null && !req.validDays().isBlank()) ? req.validDays().trim() : null);
        promo.setValidTimeFrom(req.validTimeFrom());
        promo.setValidTimeTo(req.validTimeTo());
        promo.setIsActive(req.isActive() == null || req.isActive());

        promo.setCostBearer(costShare.costBearer());
        promo.setCompanySharePct(costShare.companyPct());
        promo.setPartnerSharePct(costShare.partnerPct());
        promo.setBankSharePct(costShare.bankPct());
        promo.setFundingBankNote((req.fundingBankNote() != null && !req.fundingBankNote().isBlank()) ? req.fundingBankNote().trim() : null);

        promo.setIsMultiple(Boolean.TRUE.equals(req.isMultiple()));
        promo.setMaxMultiplePerTx(req.maxMultiplePerTx());
        promo.setRewardApplyMode(rewardApplyMode);

        promo.setMaxUsageTotal(req.maxUsageTotal());
        promo.setMaxUsagePerSite(req.maxUsagePerSite());
        promo.setMaxUsagePerMember(req.maxUsagePerMember());
        promo.setMaxUsagePerTx(req.maxUsagePerTx());

        promo.setStackMode(stackMode);
        promo.setStackGroup((req.stackGroup() != null && !req.stackGroup().isBlank()) ? req.stackGroup().trim() : null);
        promo.setIsUrgent(isUrgent);
        promo.setUrgentReason(urgentReason);

        promo.setSyncVersion(nextPromoSyncVersion());

        try {
            PromoEntity saved = promoRepository.save(promo);
            promoRepository.flush();

            if (req.items() != null) {
                replaceItemsInternal(saved, req.items());
            }
            if (req.siteIds() != null) {
                List<Integer> triggerBrandIds = loadPromoBrandIds(promoId);
                applySitesInternal(saved, triggerBrandIds, req.siteIds());
            }
            if (req.tiers() != null) {
                replaceTiersInternal(promoId, req.tiers());
            }
            if (req.payments() != null) {
                replacePaymentsInternal(promoId, req.payments());
            }
            if (req.channelIds() != null) {
                replaceChannelsInternal(promoId, req.channelIds());
            }
            if (isUrgent) {
                recordAuditLog(scope.userId(), "URGENT_SAVE", promoId, urgentReason);
            }

            return ResponseEntity.ok(saved);
        } catch (ResponseStatusException ex) {
            return ResponseEntity.status(ex.getStatusCode()).body(ex.getReason());
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode promo sudah digunakan atau referensi Unit/Brand/Partner tidak valid.");
        }
    }

    private record CostShareResult(
            String costBearer,
            BigDecimal companyPct,
            BigDecimal partnerPct,
            BigDecimal bankPct,
            String errorMessage
    ) {}

    private CostShareResult validateAndNormalizeCostShare(PromoSaveRequest req) {
        String bearer = (req.costBearer() != null && !req.costBearer().isBlank())
                ? req.costBearer().trim().toUpperCase()
                : "COMPANY";
        return switch (bearer) {
            case "COMPANY" -> new CostShareResult("COMPANY", HUNDRED, BigDecimal.ZERO, BigDecimal.ZERO, null);
            case "PARTNER" -> {
                if (req.partnerId() == null) {
                    yield new CostShareResult(null, null, null, null, "Cost bearer PARTNER mewajibkan Partner dipilih.");
                }
                yield new CostShareResult("PARTNER", BigDecimal.ZERO, HUNDRED, BigDecimal.ZERO, null);
            }
            case "BANK" -> new CostShareResult("BANK", BigDecimal.ZERO, BigDecimal.ZERO, HUNDRED, null);
            case "SHARED" -> {
                BigDecimal c = req.companySharePct() != null ? req.companySharePct() : BigDecimal.ZERO;
                BigDecimal p = req.partnerSharePct() != null ? req.partnerSharePct() : BigDecimal.ZERO;
                BigDecimal b = req.bankSharePct() != null ? req.bankSharePct() : BigDecimal.ZERO;
                if (c.compareTo(BigDecimal.ZERO) < 0 || p.compareTo(BigDecimal.ZERO) < 0 || b.compareTo(BigDecimal.ZERO) < 0) {
                    yield new CostShareResult(null, null, null, null, "Persentase cost sharing tidak boleh bernilai negatif.");
                }
                int nonZeroCount = (c.compareTo(BigDecimal.ZERO) > 0 ? 1 : 0)
                        + (p.compareTo(BigDecimal.ZERO) > 0 ? 1 : 0)
                        + (b.compareTo(BigDecimal.ZERO) > 0 ? 1 : 0);
                if (nonZeroCount < 2) {
                    yield new CostShareResult(null, null, null, null, "Mode SHARED memerlukan minimal 2 pihak dengan persentase > 0%.");
                }
                if (c.add(p).add(b).compareTo(HUNDRED) != 0) {
                    yield new CostShareResult(null, null, null, null, "Total persentase Company + Partner + Bank harus tepat 100.00%.");
                }
                yield new CostShareResult("SHARED", c, p, b, null);
            }
            default -> new CostShareResult(null, null, null, null, "Cost bearer tidak valid (gunakan COMPANY, PARTNER, BANK, atau SHARED).");
        };
    }

    @PostMapping("/{id}/request")
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public ResponseEntity<?> submitRequest(@PathVariable Long id) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        UserPromoScope scope = resolveUserPromoScope();
        assertCanAccessPromo(scope, promo);

        String st = promo.getApprovalStatus() != null ? promo.getApprovalStatus().toUpperCase() : "DRAFT";
        if (!List.of("DRAFT", "RETURNED").contains(st)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Hanya promo berstatus DRAFT atau RETURNED yang dapat diajukan.");
        }
        if (!Boolean.TRUE.equals(promo.getIsUrgent()) && minLeadDays > 0
                && promo.getStartAt().toLocalDate().isBefore(LocalDate.now().plusDays(minLeadDays))) {
            return ResponseEntity.badRequest()
                    .body("Tanggal mulai promo minimal H-" + minLeadDays + " dari hari ini.");
        }
        if (!"TX_DISC".equalsIgnoreCase(promo.getPromoType())) {
            Long triggerCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM promoitem_target WHERE promoitem_id = ? AND item_role = 'TRIGGER'",
                    Long.class, id
            );
            if (triggerCount == null || triggerCount == 0) {
                return ResponseEntity.badRequest()
                        .body("Promo non-TX_DISC wajib memiliki minimal 1 item target TRIGGER sebelum diajukan.");
            }
        }

        promo.setApprovalStatus("REQUESTED");
        promo.setRequestedBy(scope.userId());
        promo.setRequestedAt(LocalDateTime.now());
        promo.setApprovalNote(null);
        PromoEntity saved = promoRepository.save(promo);
        recordAuditLog(scope.userId(), "REQUEST", id, null);
        return ResponseEntity.ok(saved);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MANAGER-UNIT')")
    @Transactional
    public ResponseEntity<?> approve(@PathVariable Long id, @RequestBody(required = false) PromoApprovalActionRequest req) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        UserPromoScope scope = resolveUserPromoScope();
        ResponseEntity<?> guardErr = validateApproverPermission(promo, scope);
        if (guardErr != null) return guardErr;

        if (promo.getEndAt() != null && promo.getEndAt().isBefore(LocalDateTime.now())) {
            return ResponseEntity.badRequest().body("Promo yang sudah melewati tanggal berakhir tidak dapat disetujui.");
        }

        promo.setApprovalStatus("APPROVED");
        promo.setApprovedBy(scope.userId());
        promo.setApprovedAt(LocalDateTime.now());
        promo.setApprovalNote(req != null && req.note() != null && !req.note().isBlank() ? req.note().trim() : null);
        promo.setSyncVersion(nextPromoSyncVersion());
        PromoEntity saved = promoRepository.save(promo);
        recordAuditLog(scope.userId(), "APPROVE", id, promo.getApprovalNote());
        return ResponseEntity.ok(saved);
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MANAGER-UNIT')")
    @Transactional
    public ResponseEntity<?> returnPromo(@PathVariable Long id, @RequestBody(required = false) PromoApprovalActionRequest req) {
        return handleNegativeDecision(id, req, "RETURNED", "RETURN");
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'MANAGER-UNIT')")
    @Transactional
    public ResponseEntity<?> rejectPromo(@PathVariable Long id, @RequestBody(required = false) PromoApprovalActionRequest req) {
        return handleNegativeDecision(id, req, "REJECTED", "REJECT");
    }

    private ResponseEntity<?> handleNegativeDecision(Long id, PromoApprovalActionRequest req, String targetStatus, String auditAction) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        UserPromoScope scope = resolveUserPromoScope();
        ResponseEntity<?> guardErr = validateApproverPermission(promo, scope);
        if (guardErr != null) return guardErr;

        String note = req != null && req.note() != null ? req.note().trim() : "";
        if (note.isBlank()) {
            return ResponseEntity.badRequest().body("Catatan alasan wajib diisi saat mengembalikan atau menolak promo.");
        }
        promo.setApprovalStatus(targetStatus);
        promo.setApprovedBy(scope.userId());
        promo.setApprovedAt(LocalDateTime.now());
        promo.setApprovalNote(note);
        PromoEntity saved = promoRepository.save(promo);
        recordAuditLog(scope.userId(), auditAction, id, note);
        return ResponseEntity.ok(saved);
    }

    private ResponseEntity<?> validateApproverPermission(PromoEntity promo, UserPromoScope scope) {
        String st = promo.getApprovalStatus() != null ? promo.getApprovalStatus().toUpperCase() : "DRAFT";
        if (!"REQUESTED".equals(st)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Hanya promo berstatus REQUESTED yang dapat diproses approval.");
        }
        if (scope.userId() != null && promo.getRequestedBy() != null
                && Objects.equals(scope.userId(), promo.getRequestedBy())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("Separation of Duties: Pengaju promo tidak boleh menyetujui/menolak promonya sendiri.");
        }
        String role = scope.roleCode() != null ? scope.roleCode().toUpperCase() : "";
        boolean isSingleUnitNonUrgent = promo.getUnitId() != null && !Boolean.TRUE.equals(promo.getIsUrgent());
        if (isSingleUnitNonUrgent) {
            if ("MANAGER-UNIT".equals(role)) {
                if (scope.allowedUnitIds() == null || !scope.allowedUnitIds().contains(promo.getUnitId())) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN)
                            .body("Anda tidak memiliki hak akses untuk memproses promo di Unit ini.");
                }
            } else if (!"ADMIN".equals(role)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body("Approval promo 1 Unit non-urgent wajib dilakukan oleh MANAGER-UNIT terkait.");
            }
        } else {
            if (!"MANAGER".equals(role) && !"ADMIN".equals(role)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body("Approval promo Semua Unit atau Urgent wajib dilakukan oleh MANAGER atau ADMIN.");
            }
        }
        return null;
    }

    @PostMapping("/{id}/clone")
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public ResponseEntity<?> clonePromo(@PathVariable Long id, @RequestBody(required = false) PromoCloneRequest req) {
        PromoEntity src = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        UserPromoScope scope = resolveUserPromoScope();
        assertCanAccessPromo(scope, src);

        Long nextId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(promoitem_id), 0) + 1 FROM promoitem", Long.class);
        long newId = nextId != null ? nextId : 1L;

        String baseCode = (req != null && req.newPromoCode() != null && !req.newPromoCode().isBlank())
                ? req.newPromoCode().trim()
                : (src.getPromoCode() + "-C" + newId);
        if (baseCode.length() > 30) {
            baseCode = baseCode.substring(0, 30);
        }

        PromoEntity copy = new PromoEntity();
        copy.setPromoId(newId);
        copy.setPromoCode(baseCode);
        copy.setPromoName(src.getPromoName() + " (Copy)");
        copy.setPromoType(src.getPromoType());
        copy.setUnitId(src.getUnitId());
        copy.setPartnerId(src.getPartnerId());
        copy.setStartAt(src.getStartAt());
        copy.setEndAt(src.getEndAt());
        copy.setPriority(src.getPriority());
        copy.setIsCombinable(src.getIsCombinable());
        copy.setMinTxAmount(src.getMinTxAmount());
        copy.setItemMatchMode(src.getItemMatchMode());
        copy.setTriggerQty(src.getTriggerQty());
        copy.setRewardQty(src.getRewardQty());
        copy.setDiscountType(src.getDiscountType());
        copy.setDiscountValue(src.getDiscountValue());
        copy.setDiscountValue2(src.getDiscountValue2());
        copy.setBundlePrice(src.getBundlePrice());
        copy.setMaxDiscountAmount(src.getMaxDiscountAmount());
        copy.setValidDays(src.getValidDays());
        copy.setValidTimeFrom(src.getValidTimeFrom());
        copy.setValidTimeTo(src.getValidTimeTo());
        copy.setIsActive(src.getIsActive());
        copy.setApprovalStatus("DRAFT");
        copy.setCreatedBy(scope.userId());
        copy.setCostBearer(src.getCostBearer());
        copy.setCompanySharePct(src.getCompanySharePct());
        copy.setPartnerSharePct(src.getPartnerSharePct());
        copy.setBankSharePct(src.getBankSharePct());
        copy.setFundingBankNote(src.getFundingBankNote());
        copy.setIsMultiple(src.getIsMultiple());
        copy.setMaxMultiplePerTx(src.getMaxMultiplePerTx());
        copy.setRewardApplyMode(src.getRewardApplyMode());
        copy.setMaxUsageTotal(src.getMaxUsageTotal());
        copy.setMaxUsagePerSite(src.getMaxUsagePerSite());
        copy.setMaxUsagePerMember(src.getMaxUsagePerMember());
        copy.setMaxUsagePerTx(src.getMaxUsagePerTx());
        copy.setStackMode(src.getStackMode());
        copy.setStackGroup(src.getStackGroup());
        copy.setIsUrgent(false);
        copy.setUrgentReason(null);
        copy.setSyncVersion(nextPromoSyncVersion());

        PromoEntity saved = promoRepository.save(copy);
        promoRepository.flush();

        jdbcTemplate.update(
                "INSERT INTO promoitem_site (promoitem_id, site_id) SELECT ?, site_id FROM promoitem_site WHERE promoitem_id = ?",
                newId, id
        );

        List<PromoItemRequest> srcItems = jdbcTemplate.query(
                "SELECT target_type, target_code, min_qty, item_role FROM promoitem_target WHERE promoitem_id = ? ORDER BY promoitem_target_id ASC",
                (rs, r) -> new PromoItemRequest(rs.getString("target_type"), rs.getString("target_code"), rs.getBigDecimal("min_qty"), rs.getString("item_role")),
                id
        );
        for (PromoItemRequest it : srcItems) {
            Long nextItemId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(promoitem_target_id), 0) + 1 FROM promoitem_target", Long.class);
            jdbcTemplate.update(
                    "INSERT INTO promoitem_target (promoitem_target_id, promoitem_id, target_type, target_code, min_qty, item_role) VALUES (?, ?, ?, ?, ?, ?)",
                    nextItemId != null ? nextItemId : 1L, newId, it.targetType(), it.targetCode(), it.minQty(), it.itemRole()
            );
        }

        List<PromoTierRequest> srcTiers = jdbcTemplate.query(
                "SELECT min_qty, min_amount, customer_tier, discount_type, discount_value FROM promoitem_tier WHERE promoitem_id = ? ORDER BY promoitem_tier_id ASC",
                (rs, r) -> new PromoTierRequest(rs.getBigDecimal("min_qty"), rs.getBigDecimal("min_amount"), rs.getString("customer_tier"), rs.getString("discount_type"), rs.getBigDecimal("discount_value")),
                id
        );
        replaceTiersInternal(newId, srcTiers);

        List<PromoPaymentRequest> srcPayments = jdbcTemplate.query(
                "SELECT paymentmethod_id, binset_id FROM promoitem_payment WHERE promoitem_id = ? ORDER BY promoitem_payment_id ASC",
                (rs, r) -> new PromoPaymentRequest(rs.getInt("paymentmethod_id"), rs.getObject("binset_id") != null ? rs.getInt("binset_id") : null),
                id
        );
        replacePaymentsInternal(newId, srcPayments);

        List<Integer> srcChannels = jdbcTemplate.query(
                "SELECT channel_id FROM promoitem_channel WHERE promoitem_id = ? ORDER BY promoitem_channel_id ASC",
                (rs, r) -> rs.getInt("channel_id"),
                id
        );
        replaceChannelsInternal(newId, srcChannels);

        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    public ResponseEntity<String> delete(@PathVariable Long id) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id)).orElse(null);
        if (promo != null) {
            UserPromoScope scope = resolveUserPromoScope();
            assertCanAccessPromo(scope, promo);
            assertPromoUnlocked(promo);
        }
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
        return jdbcTemplate.query("""
                SELECT DISTINCT b.brand_id
                FROM promoitem_target pt
                JOIN brand b ON (UPPER(b.brand_code) = UPPER(pt.target_code) OR CAST(b.brand_id AS VARCHAR) = pt.target_code)
                WHERE pt.promoitem_id = ? AND pt.target_type = 'BRAND' AND pt.item_role = 'TRIGGER'
                ORDER BY b.brand_id ASC
                """,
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
        assertCanAccessPromo(resolveUserPromoScope(), promo);
        assertPromoUnlocked(promo);
        PromoItemDto added = insertSingleItem(promo, req);
        bumpPromoSyncVersion(id);
        return added;
    }

    private void replaceItemsInternal(PromoEntity promo, List<PromoItemRequest> items) {
        jdbcTemplate.update("DELETE FROM promoitem_target WHERE promoitem_id = ?", promo.getPromoId());
        for (PromoItemRequest itemReq : items) {
            if (itemReq != null) {
                insertSingleItem(promo, itemReq);
            }
        }
    }

    private PromoItemDto insertSingleItem(PromoEntity promo, PromoItemRequest req) {
        if (req.targetType() == null || req.targetCode() == null || req.targetCode().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target tipe dan kode wajib diisi");
        }
        String type = req.targetType().trim().toUpperCase();
        if (!List.of("BRAND", "CATEGORY", "SKU", "GROUP", "SEASON", "PRODUCT").contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target tipe tidak valid");
        }
        String role = (req.itemRole() != null && !req.itemRole().isBlank()) ? req.itemRole().trim().toUpperCase() : "TRIGGER";
        if (!List.of("TRIGGER", "REWARD", "EXCLUDE").contains(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Peran item tidak valid");
        }
        String code = req.targetCode().trim();
        validateItemAgainstPromoScope(promo, type, code, role);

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
            String type,
            String code,
            String itemRole
    ) {
        if ("REWARD".equals(itemRole)) {
            return;
        }
        if ("BRAND".equals(type)) {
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
                if (promo.getPartnerId() != null && !Objects.equals(sc.partnerId(), promo.getPartnerId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Promo ini hanya berlaku untuk SKU milik Partner terpilih.");
                }
            }
        } else if ("PRODUCT".equals(type)) {
            List<BrandScopeRow> productScopes = jdbcTemplate.query("""
                    SELECT s.brand_id, b.unit_id, s.partner_id
                    FROM sku s
                    LEFT JOIN brand b ON b.brand_id = s.brand_id
                    WHERE s.product_code = ?
                    """,
                    (rs, r) -> new BrandScopeRow(
                            rs.getObject("brand_id") != null ? rs.getInt("brand_id") : null,
                            rs.getObject("unit_id") != null ? rs.getInt("unit_id") : null,
                            rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null
                    ),
                    code
            );
            if (!productScopes.isEmpty()) {
                boolean anyMatch = productScopes.stream().anyMatch(sc ->
                        (promo.getUnitId() == null || Objects.equals(sc.unitId(), promo.getUnitId()))
                        && (promo.getPartnerId() == null || Objects.equals(sc.partnerId(), promo.getPartnerId()))
                );
                if (!anyMatch) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Kode Produk (PRODUCT) tidak memiliki SKU dalam cakupan Unit / Partner promo ini.");
                }
            }
        }
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public void deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        assertCanAccessPromo(resolveUserPromoScope(), promo);
        assertPromoUnlocked(promo);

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
        assertCanAccessPromo(resolveUserPromoScope(), promo);
        assertPromoUnlocked(promo);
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
                            "Site yang dipilih tidak memiliki Unit promo ini.");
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
                            "Site yang dipilih tidak menjual satu pun Brand dari promo ini.");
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
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        assertCanAccessPromo(resolveUserPromoScope(), promo);
        assertPromoUnlocked(promo);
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
        BigDecimal minAmount = (req.minAmount() != null && req.minAmount().compareTo(BigDecimal.ZERO) >= 0)
                ? req.minAmount()
                : BigDecimal.ZERO;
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
                INSERT INTO promoitem_tier (promoitem_tier_id, promoitem_id, min_qty, min_amount, customer_tier, discount_type, discount_value)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, tierId, promoId, minQty, minAmount, customerTier, discountType, discountValue);
        return new PromoTierDto(tierId, promoId, minQty, minAmount, customerTier, discountType, discountValue);
    }

    @DeleteMapping("/{id}/tiers/{tierId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public void deleteTier(@PathVariable Long id, @PathVariable Long tierId) {
        PromoEntity promo = promoRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promo tidak ditemukan"));
        assertCanAccessPromo(resolveUserPromoScope(), promo);
        assertPromoUnlocked(promo);

        int deleted = jdbcTemplate.update(
                "DELETE FROM promoitem_tier WHERE promoitem_id = ? AND promoitem_tier_id = ?",
                id, tierId
        );
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tier promo tidak ditemukan");
        }
        bumpPromoSyncVersion(id);
    }

    private void replacePaymentsInternal(Long promoId, List<PromoPaymentRequest> payments) {
        jdbcTemplate.update("DELETE FROM promoitem_payment WHERE promoitem_id = ?", promoId);
        for (PromoPaymentRequest p : payments) {
            if (p != null && p.paymentMethodId() != null) {
                Long nextPayId = jdbcTemplate.queryForObject(
                        "SELECT COALESCE(MAX(promoitem_payment_id), 0) + 1 FROM promoitem_payment", Long.class);
                long payId = nextPayId != null ? nextPayId : 1L;
                jdbcTemplate.update(
                        "INSERT INTO promoitem_payment (promoitem_payment_id, promoitem_id, paymentmethod_id, binset_id) VALUES (?, ?, ?, ?)",
                        payId, promoId, p.paymentMethodId(), p.binsetId()
                );
            }
        }
    }

    private void replaceChannelsInternal(Long promoId, List<Integer> rawChannelIds) {
        jdbcTemplate.update("DELETE FROM promoitem_channel WHERE promoitem_id = ?", promoId);
        List<Integer> channelIds = rawChannelIds.stream().filter(Objects::nonNull).distinct().toList();
        for (Integer channelId : channelIds) {
            Long nextChId = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(promoitem_channel_id), 0) + 1 FROM promoitem_channel", Long.class);
            long chId = nextChId != null ? nextChId : 1L;
            jdbcTemplate.update(
                    "INSERT INTO promoitem_channel (promoitem_channel_id, promoitem_id, channel_id) VALUES (?, ?, ?)",
                    chId, promoId, channelId
            );
        }
    }

    private void recordAuditLog(Long userId, String action, Long promoId, String reason) {
        if (userId == null) return;
        Long nextAuditId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(audit_id), 0) + 1 FROM audit_log", Long.class);
        long auditId = nextAuditId != null ? nextAuditId : 1L;
        jdbcTemplate.update(
                "INSERT INTO audit_log (audit_id, site_id, terminal_id, user_id, action, entity_name, entity_id, reason) VALUES (?, NULL, NULL, ?, ?, 'promoitem', ?, ?)",
                auditId, userId, action, String.valueOf(promoId), reason
        );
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
            BigDecimal discountValue2,
            BigDecimal bundlePrice,
            BigDecimal maxDiscountAmount,
            String validDays,
            LocalTime validTimeFrom,
            LocalTime validTimeTo,
            Long syncVersion,
            boolean isActive,
            String approvalStatus,
            boolean isRequested,
            boolean isApproved,
            Long createdBy,
            Long requestedBy,
            String requestedByName,
            LocalDateTime requestedAt,
            Long approvedBy,
            String approvedByName,
            LocalDateTime approvedAt,
            String approvalNote,
            String costBearer,
            BigDecimal companySharePct,
            BigDecimal partnerSharePct,
            BigDecimal bankSharePct,
            String fundingBankNote,
            boolean isMultiple,
            Short maxMultiplePerTx,
            String rewardApplyMode,
            Integer maxUsageTotal,
            Integer maxUsagePerSite,
            Integer maxUsagePerMember,
            Integer maxUsagePerTx,
            String stackMode,
            String stackGroup,
            boolean isUrgent,
            String urgentReason,
            long itemCount,
            long siteCount,
            long tierCount,
            long paymentCount,
            long channelCount,
            List<PromoSiteDto> sites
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
            BigDecimal minAmount,
            String customerTier,
            String discountType,
            BigDecimal discountValue
    ) {}

    public record PromoPaymentDto(
            Long promoPaymentId,
            Long promoId,
            Integer paymentMethodId,
            String paymentMethodCode,
            String paymentMethodName,
            Integer binsetId,
            String binsetName
    ) {}

    public record PromoChannelDto(
            Long promoChannelId,
            Long promoId,
            Integer channelId,
            String channelCode,
            String channelName
    ) {}

    public record PromoDetailDto(
            PromoEntity promo,
            String scheduleStatus,
            List<PromoBrandDto> brands,
            List<PromoSiteDto> sites,
            List<PromoItemDto> items,
            List<PromoTierDto> tiers,
            List<PromoPaymentDto> payments,
            List<PromoChannelDto> channels,
            String createdByName,
            String requestedByName,
            String approvedByName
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
            BigDecimal discountValue2,
            BigDecimal bundlePrice,
            BigDecimal maxDiscountAmount,
            String validDays,
            LocalTime validTimeFrom,
            LocalTime validTimeTo,
            Boolean isActive,
            String costBearer,
            BigDecimal companySharePct,
            BigDecimal partnerSharePct,
            BigDecimal bankSharePct,
            String fundingBankNote,
            Boolean isMultiple,
            Short maxMultiplePerTx,
            String rewardApplyMode,
            Integer maxUsageTotal,
            Integer maxUsagePerSite,
            Integer maxUsagePerMember,
            Integer maxUsagePerTx,
            String stackMode,
            String stackGroup,
            Boolean isUrgent,
            String urgentReason,
            List<Integer> siteIds,
            List<PromoItemRequest> items,
            List<PromoTierRequest> tiers,
            List<PromoPaymentRequest> payments,
            List<Integer> channelIds
    ) {
        public PromoSaveRequest(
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
        ) {
            this(
                    promoId, promoCode, promoName, promoType, unitId, partnerId, brandIds,
                    startAt, endAt, priority, isCombinable, minTxAmount, itemMatchMode,
                    triggerQty, rewardQty, discountType, discountValue, null, bundlePrice,
                    maxDiscountAmount, validDays, validTimeFrom, validTimeTo, isActive,
                    null, null, null, null, null, null, null, null, null, null, null, null,
                    null, null, null, null, siteIds, items, tiers, null, null
            );
        }
    }

    public record PromoItemRequest(String targetType, String targetCode, BigDecimal minQty, String itemRole) {}

    public record PromoSitesRequest(List<Integer> siteIds) {}

    public record PromoTierRequest(
            BigDecimal minQty,
            BigDecimal minAmount,
            String customerTier,
            String discountType,
            BigDecimal discountValue
    ) {
        public PromoTierRequest(BigDecimal minQty, String customerTier, String discountType, BigDecimal discountValue) {
            this(minQty, BigDecimal.ZERO, customerTier, discountType, discountValue);
        }
    }

    public record PromoPaymentRequest(Integer paymentMethodId, Integer binsetId) {}

    public record PromoApprovalActionRequest(String note) {}

    public record PromoCloneRequest(String newPromoCode) {}

    public record UnitOptionDto(Integer unitId, String unitCode, String unitName, boolean isActive) {}

    public record PartnerOptionDto(Integer partnerId, String partnerName, boolean isActive) {}

    public record SkuOptionDto(
            Long skuId,
            String skuCode,
            String skuName,
            String category,
            String group,
            Short seasonId,
            String productCode,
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

    public record PaymentMethodOptionDto(Integer paymentMethodId, String paymentMethodCode, String paymentMethodName) {}

    public record BinsetOptionDto(Integer binsetId, String binsetName) {}

    public record ChannelOptionDto(Integer channelId, String channelCode, String channelName) {}

    public record CategoryOptionDto(Integer ctgId, String ctgCode, String ctgName, Integer groId, String groName) {}

    public record GroupOptionDto(Integer groId, String groName, String groDescr) {}

    public record SeasonOptionDto(Short seaId, String seaCode, String seaName, Short seaYear, String seagroup) {}

    public record PromoTargetOptionsDto(
            List<UnitOptionDto> units,
            List<PartnerOptionDto> partners,
            List<SkuOptionDto> skus,
            List<BrandOptionDto> brands,
            List<String> categories,
            List<SiteOptionDto> sites,
            List<String> groups,
            List<String> seasons,
            List<String> products,
            List<PaymentMethodOptionDto> paymentMethods,
            List<BinsetOptionDto> binsets,
            List<ChannelOptionDto> channels,
            List<CategoryOptionDto> categoryOptions,
            List<GroupOptionDto> groupOptions,
            List<SeasonOptionDto> seasonOptions
    ) {}
}
