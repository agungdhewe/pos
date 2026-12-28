package pos.admin.controller;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
                LEFT JOIN menu_item m ON m.menu_key = rm.menu_key
                LEFT JOIN menu_group mg ON mg.group_id = m.group_id
                WHERE LOWER(u.username) = LOWER(?)
                  AND COALESCE(m.is_active, TRUE) = TRUE
                  AND (m.group_id IS NULL OR COALESCE(mg.is_active, TRUE) = TRUE)
                ORDER BY
                    CASE WHEN m.group_id IS NULL THEN 0 ELSE 1 END ASC,
                    COALESCE(mg.sort_order, 0) ASC,
                    COALESCE(m.sort_order, 100) ASC,
                    rm.menu_key ASC
                """,
                (rs, rowNum) -> rs.getString("menu_key"),
                authentication.getName()
        );
        List<Map<String, Object>> menuGroups = loadAllowedMenuGroups(authentication.getName());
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
        result.put("menuGroups", menuGroups);
        result.put("allowViewItemCost", allowViewItemCost);
        result.put("footerCopyright", footerCopyright);
        result.put("buildTime", BUILD_TIME_FMT.format(buildInstant));
        return result;
    }

    private List<Map<String, Object>> loadAllowedMenuGroups(String username) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT
                    m.menu_key,
                    m.menu_label,
                    m.icon_class AS menu_icon,
                    m.sort_order AS menu_sort_order,
                    mg.group_id,
                    mg.group_code,
                    mg.group_name,
                    mg.icon_class AS group_icon,
                    mg.is_collapsible,
                    mg.default_expanded
                FROM role_menu rm
                JOIN "user" u ON u.role_id = rm.role_id
                JOIN menu_item m ON m.menu_key = rm.menu_key
                LEFT JOIN menu_group mg ON mg.group_id = m.group_id
                WHERE LOWER(u.username) = LOWER(?)
                  AND m.is_active = TRUE
                  AND (m.group_id IS NULL OR mg.is_active = TRUE)
                ORDER BY
                    CASE WHEN m.group_id IS NULL THEN 0 ELSE 1 END ASC,
                    COALESCE(mg.sort_order, 0) ASC,
                    COALESCE(mg.group_id, 0) ASC,
                    m.sort_order ASC,
                    m.menu_id ASC
                """,
                username
        );

        Map<String, Map<String, Object>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            Object grpIdObj = r.get("group_id");
            String bucketKey = grpIdObj != null ? "G_" + grpIdObj : "PINNED";
            Map<String, Object> groupMap = grouped.computeIfAbsent(bucketKey, k -> {
                Map<String, Object> g = new LinkedHashMap<>();
                g.put("groupId", grpIdObj);
                g.put("groupCode", r.get("group_code"));
                g.put("groupName", r.get("group_name"));
                g.put("iconClass", r.get("group_icon"));
                g.put("isCollapsible", grpIdObj != null && Boolean.TRUE.equals(r.get("is_collapsible")));
                g.put("defaultExpanded", grpIdObj == null || Boolean.TRUE.equals(r.get("default_expanded")));
                g.put("items", new ArrayList<Map<String, Object>>());
                return g;
            });

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> items = (List<Map<String, Object>>) groupMap.get("items");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("menuKey", r.get("menu_key"));
            item.put("menuLabel", r.get("menu_label"));
            item.put("iconClass", r.get("menu_icon"));
            item.put("sortOrder", r.get("menu_sort_order"));
            items.add(item);
        }
        return new ArrayList<>(grouped.values());
    }
}
