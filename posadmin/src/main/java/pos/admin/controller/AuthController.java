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

        Map<String, Object> result = new java.util.HashMap<>();
        result.put("username", authentication.getName());
        result.put("roles", roles);
        result.put("allowedSiteIds", allowedSiteIds);
        result.put("allowedUnitIds", allowedUnitIds);
        result.put("partnerId", partnerId);
        result.put("footerCopyright", footerCopyright);
        result.put("buildTime", BUILD_TIME_FMT.format(buildInstant));
        return result;
    }
}
