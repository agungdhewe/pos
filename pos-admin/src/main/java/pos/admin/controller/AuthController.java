package pos.admin.controller;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AuthController {

    private static final DateTimeFormatter BUILD_TIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private static final Instant STARTUP_TIME = Instant.now();

    private final ObjectProvider<BuildProperties> buildPropertiesProvider;
    private final JdbcTemplate jdbcTemplate;
    private final String footerCopyright;

    public AuthController(
            ObjectProvider<BuildProperties> buildPropertiesProvider,
            JdbcTemplate jdbcTemplate,
            @Value("${app.footer.copyright:}") String footerCopyright
    ) {
        this.buildPropertiesProvider = buildPropertiesProvider;
        this.jdbcTemplate = jdbcTemplate;
        this.footerCopyright = footerCopyright != null ? footerCopyright : "";
    }

    @GetMapping("/me")
    public Map<String, Object> me(Authentication authentication) {
        List<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        Instant buildInstant = Optional.ofNullable(buildPropertiesProvider.getIfAvailable())
                .map(BuildProperties::getTime)
                .orElse(STARTUP_TIME);
        List<Integer> allowedSiteIds = jdbcTemplate.query(
                """
                SELECT us.site_id
                FROM user_site us
                JOIN "user" u ON u.user_id = us.user_id
                WHERE LOWER(u.username) = LOWER(?)
                ORDER BY us.site_id ASC
                """,
                (rs, rowNum) -> rs.getInt("site_id"),
                authentication.getName()
        );
        List<Integer> allowedUnitIds = jdbcTemplate.query(
                """
                SELECT uu.unit_id
                FROM user_unit uu
                JOIN "user" u ON u.user_id = uu.user_id
                WHERE LOWER(u.username) = LOWER(?)
                ORDER BY uu.unit_id ASC
                """,
                (rs, rowNum) -> rs.getInt("unit_id"),
                authentication.getName()
        );
        List<Integer> partnerRows = jdbcTemplate.query(
                "SELECT partner_id FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                (rs, rowNum) -> rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                authentication.getName()
        );
        Integer partnerId = partnerRows.isEmpty() ? null : partnerRows.getFirst();

        List<String> allowedMenus = jdbcTemplate.query(
                """
                SELECT rm.menu_key
                FROM role_menu rm
                JOIN "user" u ON u.role_id = rm.role_id
                WHERE LOWER(u.username) = LOWER(?)
                ORDER BY rm.menu_key ASC
                """,
                (rs, rowNum) -> rs.getString("menu_key"),
                authentication.getName()
        );
        List<Boolean> costFlags = jdbcTemplate.query(
                """
                SELECT r.allow_view_item_cost
                FROM role r
                JOIN "user" u ON u.role_id = r.role_id
                WHERE LOWER(u.username) = LOWER(?)
                """,
                (rs, rowNum) -> rs.getBoolean("allow_view_item_cost"),
                authentication.getName()
        );
        boolean allowViewItemCost = !costFlags.isEmpty() && Boolean.TRUE.equals(costFlags.getFirst());

        List<Map<String, Object>> userMetaRows = jdbcTemplate.queryForList(
                """
                SELECT u.full_name, r.role_code, r.role_name, p.partner_name
                FROM "user" u
                LEFT JOIN role r ON r.role_id = u.role_id
                LEFT JOIN partner p ON p.partner_id = u.partner_id
                WHERE LOWER(u.username) = LOWER(?)
                """,
                authentication.getName()
        );
        String fullName = authentication.getName();
        String roleCode = "";
        String roleName = "";
        String partnerName = null;
        if (!userMetaRows.isEmpty()) {
            Map<String, Object> row = userMetaRows.getFirst();
            if (row.get("full_name") != null) fullName = String.valueOf(row.get("full_name"));
            if (row.get("role_code") != null) roleCode = String.valueOf(row.get("role_code"));
            if (row.get("role_name") != null) roleName = String.valueOf(row.get("role_name"));
            if (row.get("partner_name") != null) partnerName = String.valueOf(row.get("partner_name"));
        }

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("username", authentication.getName());
        result.put("fullName", fullName);
        result.put("roleCode", roleCode);
        result.put("roleName", roleName);
        result.put("partnerName", partnerName);
        result.put("roles", roles);
        result.put("allowedSiteIds", allowedSiteIds);
        result.put("allowedUnitIds", allowedUnitIds);
        result.put("partnerId", partnerId);
        result.put("allowedMenus", allowedMenus);
        result.put("allowViewItemCost", allowViewItemCost);
        result.put("footerCopyright", footerCopyright);
        result.put("buildTime", BUILD_TIME_FMT.format(buildInstant));
        return result;
    }
}
