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
        return Map.of(
                "username", authentication.getName(),
                "roles", roles,
                "allowedSiteIds", allowedSiteIds,
                "footerCopyright", footerCopyright,
                "buildTime", BUILD_TIME_FMT.format(buildInstant)
        );
    }
}
