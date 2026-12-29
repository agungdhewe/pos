package pos.admin.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
public class DashboardController {

    private final JdbcTemplate jdbcTemplate;

    public DashboardController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public Map<String, Object> summary(Authentication authentication) {
        return baseMeta(resolveContext(authentication));
    }

    @GetMapping("/kpi")
    public Map<String, Object> kpi(Authentication authentication) {
        UserDashboardContext ctx = resolveContext(authentication);
        return switch (ctx.roleCode()) {
            case "PARTNER" -> buildPartnerKpi(ctx);
            case "SUPERVISOR" -> buildSupervisorKpi(ctx);
            case "MANAGER" -> buildManagerKpi(ctx);
            case "CASHIER" -> buildCashierKpi(ctx);
            default -> buildAdminKpi();
        };
    }

    @GetMapping("/activity")
    public Map<String, Object> activity(Authentication authentication) {
        UserDashboardContext ctx = resolveContext(authentication);
        return switch (ctx.roleCode()) {
            case "PARTNER" -> buildPartnerActivity(ctx);
            case "SUPERVISOR" -> buildSupervisorActivity(ctx);
            case "MANAGER" -> buildManagerActivity(ctx);
            case "CASHIER" -> buildCashierActivity(ctx);
            default -> buildAdminActivity();
        };
    }

    @GetMapping("/counts")
    public Map<String, Object> counts(Authentication authentication) {
        UserDashboardContext ctx = resolveContext(authentication);
        return switch (ctx.roleCode()) {
            case "PARTNER" -> buildPartnerCounts(ctx);
            case "SUPERVISOR" -> buildSupervisorCounts(ctx);
            case "MANAGER" -> buildManagerCounts(ctx);
            case "CASHIER" -> Map.of();
            default -> buildAdminCounts();
        };
    }

    private UserDashboardContext resolveContext(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            return new UserDashboardContext(null, "admin", "Administrator", "ADMIN", "Administrator", null, null, List.of(), List.of());
        }
        String username = authentication.getName();
        List<UserMetaRow> users = jdbcTemplate.query("""
                SELECT
                    u.user_id,
                    u.username,
                    u.full_name,
                    COALESCE(UPPER(r.role_code), 'ADMIN') AS role_code,
                    COALESCE(r.role_name, 'Administrator') AS role_name,
                    u.partner_id,
                    p.partner_name
                FROM "user" u
                LEFT JOIN role r ON r.role_id = u.role_id
                LEFT JOIN partner p ON p.partner_id = u.partner_id
                WHERE LOWER(u.username) = LOWER(?)
                """,
                (rs, rowNum) -> new UserMetaRow(
                        rs.getLong("user_id"),
                        rs.getString("username"),
                        rs.getString("full_name"),
                        rs.getString("role_code"),
                        rs.getString("role_name"),
                        rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                        rs.getString("partner_name")
                ),
                username
        );

        if (users.isEmpty()) {
            String fallbackRole = authentication.getAuthorities().stream()
                    .map(a -> a.getAuthority().replace("ROLE_", "").toUpperCase())
                    .findFirst()
                    .orElse("ADMIN");
            return new UserDashboardContext(null, username, username, fallbackRole, fallbackRole, null, null, List.of(), List.of());
        }

        UserMetaRow u = users.getFirst();
        List<Integer> siteIds = jdbcTemplate.query(
                "SELECT site_id FROM user_site WHERE user_id = ? ORDER BY site_id ASC",
                (rs, rowNum) -> rs.getInt("site_id"),
                u.userId()
        );
        List<Integer> unitIds = jdbcTemplate.query(
                "SELECT unit_id FROM user_unit WHERE user_id = ? ORDER BY unit_id ASC",
                (rs, rowNum) -> rs.getInt("unit_id"),
                u.userId()
        );

        return new UserDashboardContext(
                u.userId(),
                u.username(),
                u.fullName(),
                u.roleCode(),
                u.roleName(),
                u.partnerId(),
                u.partnerName(),
                siteIds,
                unitIds
        );
    }

    private Map<String, Object> buildAdminKpi() {
        Map<String, Object> out = new HashMap<>();

        SalesTotals todaySales = querySalesTotals(" AND st.tx_date >= CURRENT_DATE", List.of());
        out.put("todayTxCount", todaySales.txCount());
        out.put("todaySalesAmount", todaySales.netAmount());
        out.put("todaySalesQty", todaySales.totalQty());

        long totalTerminals = queryCount("SELECT COUNT(*) FROM terminal");
        long onlineTerminals = queryCount("""
                SELECT COUNT(*) FROM terminal t
                JOIN terminal_status ts ON ts.terminal_id = t.terminal_id
                WHERE t.is_active = TRUE AND ts.last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes'
                """);
        out.put("totalTerminals", totalTerminals);
        out.put("onlineTerminals", onlineTerminals);
        out.put("offlineTerminals", Math.max(0L, totalTerminals - onlineTerminals));

        out.put("openShiftsCount", queryCount("SELECT COUNT(*) FROM shift WHERE shift_status = 'OPEN'"));
        out.put("todayClosedShiftsCount", queryCount("SELECT COUNT(*) FROM shift WHERE shift_status = 'CLOSED' AND closed_at >= CURRENT_DATE"));
        out.put("todayVoidReturnCount", queryCount("SELECT COUNT(*) FROM sales_tx WHERE tx_date >= CURRENT_DATE AND txstatus_id IN (2, 3)"));
        return out;
    }

    private Map<String, Object> buildAdminCounts() {
        Map<String, Object> counts = jdbcTemplate.queryForObject("""
                SELECT
                    (SELECT COUNT(*) FROM unit) AS total_units,
                    (SELECT COUNT(*) FROM partner) AS total_partners,
                    (SELECT COUNT(*) FROM brand) AS total_brands,
                    (SELECT COUNT(*) FROM sku) AS total_skus,
                    (SELECT COUNT(*) FROM site) AS total_sites,
                    (SELECT COUNT(*) FROM device) AS total_devices,
                    (SELECT COUNT(*) FROM paymentmethod) AS total_payment_methods,
                    (SELECT COUNT(*) FROM binset) AS total_binsets,
                    (SELECT COUNT(*) FROM "user") AS total_users,
                    (SELECT COUNT(*) FROM salesperson) AS total_salespersons,
                    (SELECT COUNT(*) FROM customer) AS total_customers,
                    (SELECT COUNT(*) FROM promoitem) AS total_promos
                """,
                (rs, rowNum) -> {
                    Map<String, Object> out = new HashMap<>();
                    out.put("totalUnits", rs.getLong("total_units"));
                    out.put("totalPartners", rs.getLong("total_partners"));
                    out.put("totalBrands", rs.getLong("total_brands"));
                    out.put("totalSkus", rs.getLong("total_skus"));
                    out.put("totalSites", rs.getLong("total_sites"));
                    out.put("totalDevices", rs.getLong("total_devices"));
                    out.put("totalPaymentMethods", rs.getLong("total_payment_methods"));
                    out.put("totalBinsets", rs.getLong("total_binsets"));
                    out.put("totalUsers", rs.getLong("total_users"));
                    out.put("totalSalespersons", rs.getLong("total_salespersons"));
                    out.put("totalCustomers", rs.getLong("total_customers"));
                    out.put("totalPromos", rs.getLong("total_promos"));
                    return out;
                }
        );
        return counts != null ? counts : Map.of();
    }

    private Map<String, Object> buildAdminActivity() {
        Map<String, Object> out = new HashMap<>();

        List<TerminalHealthDto> attentionTerminals = jdbcTemplate.query("""
                SELECT
                    t.terminal_id,
                    t.terminal_code,
                    t.terminal_name,
                    s.site_code,
                    ts.pos_version,
                    ts.last_sync_at,
                    COALESCE(ts.last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes', FALSE) AS online
                FROM terminal t
                JOIN site s ON s.site_id = t.site_id
                LEFT JOIN terminal_status ts ON ts.terminal_id = t.terminal_id
                WHERE t.is_active = TRUE
                ORDER BY ts.last_sync_at DESC NULLS LAST, t.terminal_id ASC
                LIMIT 6
                """,
                (rs, rowNum) -> {
                    Timestamp sync = rs.getTimestamp("last_sync_at");
                    return new TerminalHealthDto(
                            rs.getShort("terminal_id"),
                            rs.getString("terminal_code"),
                            rs.getString("terminal_name"),
                            rs.getString("site_code"),
                            rs.getString("pos_version"),
                            sync != null ? sync.toLocalDateTime().toString() : null,
                            rs.getBoolean("online")
                    );
                }
        );
        out.put("attentionTerminals", attentionTerminals);

        List<AuditItemDto> recentAudits = jdbcTemplate.query("""
                SELECT
                    a.audit_id,
                    s.site_code,
                    t.terminal_code,
                    u.username,
                    a.action,
                    a.entity_name,
                    a.entity_id,
                    a.reason,
                    a.created_at
                FROM audit_log a
                JOIN site s ON s.site_id = a.site_id
                JOIN terminal t ON t.terminal_id = a.terminal_id
                JOIN "user" u ON u.user_id = a.user_id
                ORDER BY a.created_at DESC, a.audit_id DESC
                LIMIT 6
                """,
                (rs, rowNum) -> {
                    Timestamp created = rs.getTimestamp("created_at");
                    return new AuditItemDto(
                            rs.getLong("audit_id"),
                            rs.getString("site_code"),
                            rs.getString("terminal_code"),
                            rs.getString("username"),
                            rs.getString("action"),
                            rs.getString("entity_name"),
                            rs.getString("entity_id"),
                            rs.getString("reason"),
                            created != null ? created.toLocalDateTime().toString() : null
                    );
                }
        );
        out.put("recentAudits", recentAudits);
        return out;
    }

    private Map<String, Object> buildManagerKpi(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        List<Object> siteParams = new ArrayList<>();
        String siteFilter = buildInClause("st.site_id", ctx.allowedSiteIds(), siteParams);

        SalesTotals todaySales = querySalesTotals(" AND st.tx_date >= CURRENT_DATE" + siteFilter, siteParams);
        SalesTotals monthSales = querySalesTotals(" AND st.tx_date >= date_trunc('month', CURRENT_DATE)" + siteFilter, siteParams);

        BigDecimal avgBasket = todaySales.txCount() > 0
                ? todaySales.netAmount().divide(BigDecimal.valueOf(todaySales.txCount()), 0, RoundingMode.HALF_UP)
                : (monthSales.txCount() > 0
                    ? monthSales.netAmount().divide(BigDecimal.valueOf(monthSales.txCount()), 0, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO);

        out.put("todayTxCount", todaySales.txCount());
        out.put("todaySalesAmount", todaySales.netAmount());
        out.put("todaySalesQty", todaySales.totalQty());
        out.put("monthTxCount", monthSales.txCount());
        out.put("monthSalesAmount", monthSales.netAmount());
        out.put("monthSalesQty", monthSales.totalQty());
        out.put("avgBasketSize", avgBasket);
        return out;
    }

    private Map<String, Object> buildManagerCounts(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        long scopedSitesCount = ctx.allowedSiteIds().isEmpty()
                ? queryCount("SELECT COUNT(*) FROM site WHERE is_active = TRUE")
                : ctx.allowedSiteIds().size();
        long scopedUnitsCount = ctx.allowedUnitIds().isEmpty()
                ? queryCount("SELECT COUNT(*) FROM unit WHERE is_active = TRUE")
                : ctx.allowedUnitIds().size();
        out.put("scopedSitesCount", scopedSitesCount);
        out.put("scopedUnitsCount", scopedUnitsCount);

        out.put("runningPromosCount", queryCount(
                "SELECT COUNT(*) FROM promoitem WHERE is_active = TRUE AND start_at <= CURRENT_TIMESTAMP AND end_at >= CURRENT_TIMESTAMP"
        ));
        out.put("pendingPromosCount", queryCount(
                "SELECT COUNT(*) FROM promoitem WHERE is_active = TRUE AND start_at > CURRENT_TIMESTAMP"
        ));
        return out;
    }

    private Map<String, Object> buildManagerActivity(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();

        List<SitePerformanceDto> topSites = jdbcTemplate.query("""
                SELECT
                    s.site_code,
                    s.site_name,
                    COUNT(st.tx_id) AS tx_count,
                    COALESCE(SUM(st.net_amount), 0) AS sales_amount
                FROM site s
                LEFT JOIN sales_tx st ON st.site_id = s.site_id
                    AND st.txstatus_id = 1
                    AND st.tx_date >= date_trunc('month', CURRENT_DATE)
                WHERE s.is_active = TRUE
                """ + buildInClause("s.site_id", ctx.allowedSiteIds(), new ArrayList<>()) + """
                 GROUP BY s.site_id, s.site_code, s.site_name
                ORDER BY sales_amount DESC, s.site_id ASC
                LIMIT 8
                """,
                (rs, rowNum) -> new SitePerformanceDto(
                        rs.getString("site_code"),
                        rs.getString("site_name"),
                        rs.getLong("tx_count"),
                        rs.getBigDecimal("sales_amount")
                ),
                ctx.allowedSiteIds().toArray()
        );
        out.put("topSites", topSites);

        List<Object> pmParams = new ArrayList<>();
        String pmSiteFilter = buildInClause("st.site_id", ctx.allowedSiteIds(), pmParams);
        List<PaymentMixDto> paymentMix = jdbcTemplate.query("""
                SELECT
                    pm.paymentmethod_code,
                    pm.paymentmethod_name,
                    COUNT(DISTINCT p.tx_id) AS tx_count,
                    COALESCE(SUM(p.amount), 0) AS total_amount
                FROM sales_tx_payment p
                JOIN sales_tx st ON st.tx_id = p.tx_id
                JOIN paymentmethod pm ON pm.paymentmethod_id = p.paymentmethod_id
                WHERE st.txstatus_id = 1
                  AND st.tx_date >= date_trunc('month', CURRENT_DATE)
                """ + pmSiteFilter + """
                 GROUP BY pm.paymentmethod_id, pm.paymentmethod_code, pm.paymentmethod_name
                ORDER BY total_amount DESC
                """,
                (rs, rowNum) -> new PaymentMixDto(
                        rs.getString("paymentmethod_code"),
                        rs.getString("paymentmethod_name"),
                        rs.getLong("tx_count"),
                        rs.getBigDecimal("total_amount")
                ),
                pmParams.toArray()
        );
        out.put("paymentMix", paymentMix);
        return out;
    }

    private Map<String, Object> buildSupervisorKpi(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        List<Integer> siteIds = ctx.allowedSiteIds();

        List<Object> salesParams = new ArrayList<>();
        String salesSiteFilter = buildInClause("st.site_id", siteIds, salesParams);
        SalesTotals todaySales = querySalesTotals(" AND st.tx_date >= CURRENT_DATE" + salesSiteFilter, salesParams);
        out.put("todayTxCount", todaySales.txCount());
        out.put("todaySalesAmount", todaySales.netAmount());
        out.put("todaySalesQty", todaySales.totalQty());

        List<Object> termParams = new ArrayList<>();
        String termSiteFilter = buildInClause("t.site_id", siteIds, termParams);
        long totalTerminals = queryCountWithParams("SELECT COUNT(*) FROM terminal t WHERE 1=1" + termSiteFilter, termParams);
        long onlineTerminals = queryCountWithParams("""
                SELECT COUNT(*) FROM terminal t
                JOIN terminal_status ts ON ts.terminal_id = t.terminal_id
                WHERE t.is_active = TRUE
                  AND ts.last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes'
                """ + termSiteFilter, termParams);
        out.put("totalTerminals", totalTerminals);
        out.put("onlineTerminals", onlineTerminals);
        out.put("offlineTerminals", Math.max(0L, totalTerminals - onlineTerminals));

        List<Object> shiftCountParams = new ArrayList<>();
        String shiftSiteFilter = buildInClause("sh.site_id", siteIds, shiftCountParams);
        out.put("openShiftsCount", queryCountWithParams(
                "SELECT COUNT(*) FROM shift sh WHERE sh.shift_status = 'OPEN'" + shiftSiteFilter,
                shiftCountParams
        ));

        List<Object> vrParams = new ArrayList<>();
        String vrSiteFilter = buildInClause("st.site_id", siteIds, vrParams);
        out.put("todayVoidCount", queryCountWithParams(
                "SELECT COUNT(*) FROM sales_tx st WHERE st.tx_date >= CURRENT_DATE AND st.txstatus_id = 2" + vrSiteFilter,
                vrParams
        ));
        out.put("todayReturnCount", queryCountWithParams(
                "SELECT COUNT(*) FROM sales_tx st WHERE st.tx_date >= CURRENT_DATE AND st.txstatus_id = 3" + vrSiteFilter,
                vrParams
        ));
        return out;
    }

    private Map<String, Object> buildSupervisorCounts(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        List<Integer> siteIds = ctx.allowedSiteIds();
        List<Object> assignedSiteParams = new ArrayList<>();
        String assignedSiteClause = buildInClause("s.site_id", siteIds, assignedSiteParams);
        List<String> managedSiteCodes = jdbcTemplate.query(
                "SELECT s.site_code FROM site s WHERE s.is_active = TRUE" + assignedSiteClause + " ORDER BY s.site_id ASC",
                (rs, rowNum) -> rs.getString("site_code"),
                assignedSiteParams.toArray()
        );
        out.put("managedSiteCodes", managedSiteCodes);
        return out;
    }

    private Map<String, Object> buildSupervisorActivity(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        List<Integer> siteIds = ctx.allowedSiteIds();

        List<Object> openShiftsParams = new ArrayList<>();
        String openShiftFilter = buildInClause("sh.site_id", siteIds, openShiftsParams);
        List<OpenShiftSummaryDto> openShifts = jdbcTemplate.query("""
                SELECT
                    sh.shift_id,
                    s.site_code,
                    t.terminal_code,
                    u.full_name AS cashier_name,
                    sh.opened_at,
                    sh.opening_cash,
                    COALESCE(tx.sales_amount, 0) AS current_sales
                FROM shift sh
                JOIN site s ON s.site_id = sh.site_id
                JOIN terminal t ON t.terminal_id = sh.terminal_id
                JOIN "user" u ON u.user_id = sh.cashier_id
                LEFT JOIN (
                    SELECT shift_id, COALESCE(SUM(net_amount), 0) AS sales_amount
                    FROM sales_tx
                    WHERE txstatus_id = 1
                    GROUP BY shift_id
                ) tx ON tx.shift_id = sh.shift_id
                WHERE sh.shift_status = 'OPEN'
                """ + openShiftFilter + """
                 ORDER BY sh.opened_at DESC
                LIMIT 8
                """,
                (rs, rowNum) -> {
                    Timestamp opened = rs.getTimestamp("opened_at");
                    return new OpenShiftSummaryDto(
                            rs.getLong("shift_id"),
                            rs.getString("site_code"),
                            rs.getString("terminal_code"),
                            rs.getString("cashier_name"),
                            opened != null ? opened.toLocalDateTime().toString() : null,
                            rs.getBigDecimal("opening_cash"),
                            rs.getBigDecimal("current_sales")
                    );
                },
                openShiftsParams.toArray()
        );
        out.put("openShifts", openShifts);

        List<Object> alertParams = new ArrayList<>();
        String alertFilter = buildInClause("st.site_id", siteIds, alertParams);
        List<VoidReturnTxDto> recentVoidReturns = jdbcTemplate.query("""
                SELECT
                    st.tx_number,
                    s.site_code,
                    t.terminal_code,
                    u.full_name AS cashier_name,
                    ts.txstatus_code,
                    st.void_reason,
                    st.net_amount,
                    st.tx_date
                FROM sales_tx st
                JOIN site s ON s.site_id = st.site_id
                JOIN terminal t ON t.terminal_id = st.terminal_id
                JOIN "user" u ON u.user_id = st.cashier_id
                JOIN txstatus ts ON ts.txstatus_id = st.txstatus_id
                WHERE st.txstatus_id IN (2, 3)
                """ + alertFilter + """
                 ORDER BY st.tx_date DESC, st.tx_id DESC
                LIMIT 8
                """,
                (rs, rowNum) -> {
                    Timestamp dt = rs.getTimestamp("tx_date");
                    return new VoidReturnTxDto(
                            rs.getString("tx_number"),
                            rs.getString("site_code"),
                            rs.getString("terminal_code"),
                            rs.getString("cashier_name"),
                            rs.getString("txstatus_code"),
                            rs.getString("void_reason"),
                            rs.getBigDecimal("net_amount"),
                            dt != null ? dt.toLocalDateTime().toString() : null
                    );
                },
                alertParams.toArray()
        );
        out.put("recentVoidReturns", recentVoidReturns);
        return out;
    }

    private Map<String, Object> buildPartnerKpi(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        Integer partnerId = ctx.partnerId();
        if (partnerId == null) {
            out.put("partnerTodayAmount", BigDecimal.ZERO);
            out.put("partnerTodayQty", BigDecimal.ZERO);
            out.put("partnerTodayTxCount", 0L);
            out.put("partnerMonthAmount", BigDecimal.ZERO);
            out.put("partnerMonthQty", BigDecimal.ZERO);
            out.put("partnerMonthTxCount", 0L);
            return out;
        }

        ConsignmentTotals todayCons = queryConsignmentTotals(partnerId, " AND st.tx_date >= CURRENT_DATE");
        ConsignmentTotals monthCons = queryConsignmentTotals(partnerId, " AND st.tx_date >= date_trunc('month', CURRENT_DATE)");

        out.put("partnerTodayAmount", todayCons.subtotal());
        out.put("partnerTodayQty", todayCons.qty());
        out.put("partnerTodayTxCount", todayCons.txCount());
        out.put("partnerMonthAmount", monthCons.subtotal());
        out.put("partnerMonthQty", monthCons.qty());
        out.put("partnerMonthTxCount", monthCons.txCount());
        return out;
    }

    private Map<String, Object> buildPartnerCounts(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        Integer partnerId = ctx.partnerId();
        if (partnerId == null) {
            out.put("partnerBrandsCount", 0L);
            out.put("partnerActiveSkusCount", 0L);
            out.put("partnerRunningPromosCount", 0L);
            out.put("partnerSalespersonsCount", 0L);
            return out;
        }
        out.put("partnerBrandsCount", queryCountWithParams(
                "SELECT COUNT(*) FROM brand WHERE partner_id = ? AND is_active = TRUE",
                List.of(partnerId)
        ));
        out.put("partnerActiveSkusCount", queryCountWithParams(
                "SELECT COUNT(*) FROM sku WHERE partner_id = ? AND sku_isdisabled = FALSE",
                List.of(partnerId)
        ));
        out.put("partnerRunningPromosCount", queryCountWithParams(
                "SELECT COUNT(*) FROM promoitem WHERE partner_id = ? AND is_active = TRUE AND start_at <= CURRENT_TIMESTAMP AND end_at >= CURRENT_TIMESTAMP",
                List.of(partnerId)
        ));
        out.put("partnerSalespersonsCount", queryCountWithParams(
                "SELECT COUNT(*) FROM salesperson WHERE partner_id = ? AND is_active = TRUE",
                List.of(partnerId)
        ));
        return out;
    }

    private Map<String, Object> buildPartnerActivity(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        Integer partnerId = ctx.partnerId();
        if (partnerId == null) {
            out.put("topPartnerSkus", List.of());
            out.put("partnerSiteSales", List.of());
            return out;
        }

        List<PartnerTopSkuDto> topPartnerSkus = jdbcTemplate.query("""
                SELECT
                    i.sku_code,
                    MAX(i.sku_name) AS sku_name,
                    COALESCE(SUM(i.qty), 0) AS total_qty,
                    COALESCE(SUM(i.subtotal), 0) AS total_subtotal
                FROM sales_tx_item i
                JOIN sales_tx st ON st.tx_id = i.tx_id
                WHERE st.txstatus_id = 1
                  AND i.partner_id = ?
                  AND st.tx_date >= date_trunc('month', CURRENT_DATE)
                GROUP BY i.sku_code
                ORDER BY total_subtotal DESC
                LIMIT 8
                """,
                (rs, rowNum) -> new PartnerTopSkuDto(
                        rs.getString("sku_code"),
                        rs.getString("sku_name"),
                        rs.getBigDecimal("total_qty"),
                        rs.getBigDecimal("total_subtotal")
                ),
                partnerId
        );
        out.put("topPartnerSkus", topPartnerSkus);

        List<SitePerformanceDto> partnerSiteSales = jdbcTemplate.query("""
                SELECT
                    s.site_code,
                    s.site_name,
                    COUNT(DISTINCT st.tx_id) AS tx_count,
                    COALESCE(SUM(i.subtotal), 0) AS sales_amount
                FROM sales_tx_item i
                JOIN sales_tx st ON st.tx_id = i.tx_id
                JOIN site s ON s.site_id = st.site_id
                WHERE st.txstatus_id = 1
                  AND i.partner_id = ?
                  AND st.tx_date >= date_trunc('month', CURRENT_DATE)
                GROUP BY s.site_id, s.site_code, s.site_name
                ORDER BY sales_amount DESC
                LIMIT 8
                """,
                (rs, rowNum) -> new SitePerformanceDto(
                        rs.getString("site_code"),
                        rs.getString("site_name"),
                        rs.getLong("tx_count"),
                        rs.getBigDecimal("sales_amount")
                ),
                partnerId
        );
        out.put("partnerSiteSales", partnerSiteSales);
        return out;
    }

    private Map<String, Object> buildCashierKpi(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        Long userId = ctx.userId();
        if (userId == null) {
            out.put("myTodayTxCount", 0L);
            out.put("myTodaySalesAmount", BigDecimal.ZERO);
            out.put("myTodaySalesQty", BigDecimal.ZERO);
            out.put("myOpenShiftsCount", 0L);
            return out;
        }

        SalesTotals myToday = querySalesTotals(" AND st.tx_date >= CURRENT_DATE AND st.cashier_id = ?", List.of(userId));
        out.put("myTodayTxCount", myToday.txCount());
        out.put("myTodaySalesAmount", myToday.netAmount());
        out.put("myTodaySalesQty", myToday.totalQty());
        out.put("myOpenShiftsCount", queryCountWithParams(
                "SELECT COUNT(*) FROM shift WHERE cashier_id = ? AND shift_status = 'OPEN'",
                List.of(userId)
        ));
        return out;
    }

    private Map<String, Object> buildCashierActivity(UserDashboardContext ctx) {
        Map<String, Object> out = new HashMap<>();
        Long userId = ctx.userId();
        if (userId == null) {
            out.put("myRecentShifts", List.of());
            return out;
        }

        List<CashierShiftItemDto> myRecentShifts = jdbcTemplate.query("""
                SELECT
                    sh.shift_id,
                    s.site_code,
                    t.terminal_code,
                    sh.opened_at,
                    sh.closed_at,
                    sh.opening_cash,
                    sh.closing_cash,
                    sh.shift_status,
                    COALESCE(tx.sales_amount, 0) AS total_sales
                FROM shift sh
                JOIN site s ON s.site_id = sh.site_id
                JOIN terminal t ON t.terminal_id = sh.terminal_id
                LEFT JOIN (
                    SELECT shift_id, COALESCE(SUM(net_amount), 0) AS sales_amount
                    FROM sales_tx
                    WHERE txstatus_id = 1
                    GROUP BY shift_id
                ) tx ON tx.shift_id = sh.shift_id
                WHERE sh.cashier_id = ?
                ORDER BY sh.opened_at DESC
                LIMIT 6
                """,
                (rs, rowNum) -> {
                    Timestamp opened = rs.getTimestamp("opened_at");
                    Timestamp closed = rs.getTimestamp("closed_at");
                    return new CashierShiftItemDto(
                            rs.getLong("shift_id"),
                            rs.getString("site_code"),
                            rs.getString("terminal_code"),
                            opened != null ? opened.toLocalDateTime().toString() : null,
                            closed != null ? closed.toLocalDateTime().toString() : null,
                            rs.getBigDecimal("opening_cash"),
                            rs.getBigDecimal("closing_cash"),
                            rs.getBigDecimal("total_sales"),
                            rs.getString("shift_status")
                    );
                },
                userId
        );
        out.put("myRecentShifts", myRecentShifts);
        return out;
    }

    private Map<String, Object> baseMeta(UserDashboardContext ctx) {
        Map<String, Object> map = new HashMap<>();
        map.put("roleCode", ctx.roleCode());
        map.put("roleName", ctx.roleName());
        map.put("fullName", ctx.fullName());
        map.put("username", ctx.username());
        map.put("partnerId", ctx.partnerId());
        map.put("partnerName", ctx.partnerName());
        return map;
    }

    private SalesTotals querySalesTotals(String extraWhere, List<Object> params) {
        List<Object> allParams = new ArrayList<>(params);
        allParams.addAll(params);
        String sql = """
                SELECT
                    (SELECT COUNT(*) FROM sales_tx st WHERE st.txstatus_id = 1%s) AS tx_count,
                    (SELECT COALESCE(SUM(st.net_amount), 0) FROM sales_tx st WHERE st.txstatus_id = 1%s) AS net_amount
                """.formatted(extraWhere, extraWhere);
        List<SalesTotals> totals = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new SalesTotals(
                        rs.getLong("tx_count"),
                        rs.getBigDecimal("net_amount"),
                        BigDecimal.ZERO
                ),
                allParams.toArray()
        );
        SalesTotals header = totals.isEmpty()
                ? new SalesTotals(0L, BigDecimal.ZERO, BigDecimal.ZERO)
                : totals.getFirst();

        String qtySql = """
                SELECT COALESCE(SUM(i.qty), 0)
                FROM sales_tx_item i
                JOIN sales_tx st ON st.tx_id = i.tx_id
                WHERE st.txstatus_id = 1
                """ + extraWhere;
        BigDecimal qty = jdbcTemplate.queryForObject(qtySql, BigDecimal.class, params.toArray());
        return new SalesTotals(
                header.txCount(),
                header.netAmount() != null ? header.netAmount() : BigDecimal.ZERO,
                qty != null ? qty : BigDecimal.ZERO
        );
    }

    private ConsignmentTotals queryConsignmentTotals(int partnerId, String extraWhere) {
        String sql = """
                SELECT
                    COUNT(DISTINCT st.tx_id) AS tx_count,
                    COALESCE(SUM(i.qty), 0) AS total_qty,
                    COALESCE(SUM(i.subtotal), 0) AS total_subtotal
                FROM sales_tx_item i
                JOIN sales_tx st ON st.tx_id = i.tx_id
                WHERE st.txstatus_id = 1
                  AND i.partner_id = ?
                """ + extraWhere;
        List<ConsignmentTotals> rows = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new ConsignmentTotals(
                        rs.getLong("tx_count"),
                        rs.getBigDecimal("total_qty"),
                        rs.getBigDecimal("total_subtotal")
                ),
                partnerId
        );
        return rows.isEmpty() ? new ConsignmentTotals(0L, BigDecimal.ZERO, BigDecimal.ZERO) : rows.getFirst();
    }

    private long queryCount(String sql) {
        Long val = jdbcTemplate.queryForObject(sql, Long.class);
        return val != null ? val : 0L;
    }

    private long queryCountWithParams(String sql, List<Object> params) {
        Long val = jdbcTemplate.queryForObject(sql, Long.class, params.toArray());
        return val != null ? val : 0L;
    }

    private static String buildInClause(String column, List<Integer> ids, List<Object> params) {
        if (ids == null || ids.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(" AND ").append(column).append(" IN (");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append("?");
            params.add(ids.get(i));
        }
        sb.append(")");
        return sb.toString();
    }

    public record UserMetaRow(
            Long userId,
            String username,
            String fullName,
            String roleCode,
            String roleName,
            Integer partnerId,
            String partnerName
    ) {}

    public record UserDashboardContext(
            Long userId,
            String username,
            String fullName,
            String roleCode,
            String roleName,
            Integer partnerId,
            String partnerName,
            List<Integer> allowedSiteIds,
            List<Integer> allowedUnitIds
    ) {}

    private record SalesTotals(long txCount, BigDecimal netAmount, BigDecimal totalQty) {}

    private record ConsignmentTotals(long txCount, BigDecimal qty, BigDecimal subtotal) {}

    public record TerminalHealthDto(
            Short terminalId,
            String terminalCode,
            String terminalName,
            String siteCode,
            String posVersion,
            String lastSyncAt,
            boolean online
    ) {}

    public record AuditItemDto(
            Long auditId,
            String siteCode,
            String terminalCode,
            String username,
            String action,
            String entityName,
            String entityId,
            String reason,
            String createdAt
    ) {}

    public record SitePerformanceDto(
            String siteCode,
            String siteName,
            long txCount,
            BigDecimal salesAmount
    ) {}

    public record PaymentMixDto(
            String paymentmethodCode,
            String paymentmethodName,
            long txCount,
            BigDecimal totalAmount
    ) {}

    public record OpenShiftSummaryDto(
            Long shiftId,
            String siteCode,
            String terminalCode,
            String cashierName,
            String openedAt,
            BigDecimal openingCash,
            BigDecimal currentSales
    ) {}

    public record VoidReturnTxDto(
            String txNumber,
            String siteCode,
            String terminalCode,
            String cashierName,
            String txstatusCode,
            String voidReason,
            BigDecimal netAmount,
            String txDate
    ) {}

    public record PartnerTopSkuDto(
            String skuCode,
            String skuName,
            BigDecimal totalQty,
            BigDecimal totalSubtotal
    ) {}

    public record CashierShiftItemDto(
            Long shiftId,
            String siteCode,
            String terminalCode,
            String openedAt,
            String closedAt,
            BigDecimal openingCash,
            BigDecimal closingCash,
            BigDecimal totalSales,
            String shiftStatus
    ) {}
}
