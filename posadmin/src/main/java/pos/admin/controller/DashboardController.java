package pos.admin.controller;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pos.admin.repository.PromoRepository;
import pos.admin.repository.SiteRepository;
import pos.admin.repository.SkuRepository;
import pos.admin.repository.TerminalRepository;
import pos.admin.repository.UserRepository;

@RestController
@RequestMapping("/api/admin/dashboard")
public class DashboardController {

    private static final String TODAY_SALES_SQL = """
            SELECT
                COUNT(*) AS today_tx_count,
                COALESCE(SUM(t.net_amount), 0) AS today_amount,
                COALESCE((
                    SELECT SUM(i.qty)
                    FROM sales_tx_item i
                    JOIN sales_tx st ON st.tx_id = i.tx_id
                    WHERE st.tx_date >= CURRENT_DATE AND st.txstatus_id = 1
                ), 0) AS today_qty
            FROM sales_tx t
            WHERE t.tx_date >= CURRENT_DATE AND t.txstatus_id = 1
            """;

    private static final String TERMINAL_ONLINE_COUNT_SQL = """
            SELECT COUNT(*) FROM terminal t
            JOIN terminal_status ts ON ts.terminal_id = t.terminal_id
            WHERE ts.last_seen_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes'
            """;

    private final SkuRepository skuRepository;
    private final SiteRepository siteRepository;
    private final TerminalRepository terminalRepository;
    private final UserRepository userRepository;
    private final PromoRepository promoRepository;
    private final JdbcTemplate jdbcTemplate;

    public DashboardController(
            SkuRepository skuRepository,
            SiteRepository siteRepository,
            TerminalRepository terminalRepository,
            UserRepository userRepository,
            PromoRepository promoRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.skuRepository = skuRepository;
        this.siteRepository = siteRepository;
        this.terminalRepository = terminalRepository;
        this.userRepository = userRepository;
        this.promoRepository = promoRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public Map<String, Object> summary() {
        long totalTerminals = terminalRepository.count();
        Long onlineCount = jdbcTemplate.queryForObject(TERMINAL_ONLINE_COUNT_SQL, Long.class);
        long onlineTerminals = onlineCount != null ? onlineCount : 0L;
        long offlineTerminals = Math.max(0L, totalTerminals - onlineTerminals);

        Map<String, Object> sales = jdbcTemplate.queryForMap(TODAY_SALES_SQL);
        BigDecimal todaySalesAmount = (BigDecimal) sales.getOrDefault("today_amount", BigDecimal.ZERO);
        BigDecimal todaySalesQty = (BigDecimal) sales.getOrDefault("today_qty", BigDecimal.ZERO);

        Long unitCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM unit", Long.class);
        Long partnerCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM partner", Long.class);
        Long brandCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM brand", Long.class);
        Long salespersonCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM salesperson", Long.class);

        return Map.ofEntries(
                Map.entry("totalUnits", unitCount != null ? unitCount : 0L),
                Map.entry("totalPartners", partnerCount != null ? partnerCount : 0L),
                Map.entry("totalBrands", brandCount != null ? brandCount : 0L),
                Map.entry("totalSalespersons", salespersonCount != null ? salespersonCount : 0L),
                Map.entry("totalSkus", skuRepository.count()),
                Map.entry("totalSites", siteRepository.count()),
                Map.entry("totalTerminals", totalTerminals),
                Map.entry("onlineTerminals", onlineTerminals),
                Map.entry("offlineTerminals", offlineTerminals),
                Map.entry("totalUsers", userRepository.count()),
                Map.entry("totalPromos", promoRepository.count()),
                Map.entry("todaySalesAmount", todaySalesAmount),
                Map.entry("todaySalesQty", todaySalesQty)
        );
    }
}
