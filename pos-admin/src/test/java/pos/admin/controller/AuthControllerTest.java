package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class AuthControllerTest {

    @Test
    @SuppressWarnings("unchecked")
    void meIncludesFooterCopyrightAndFormattedBuildTime() {
        Properties props = new Properties();
        props.setProperty("time", Instant.parse("2026-12-26T05:59:00Z").toString());
        BuildProperties buildProperties = new BuildProperties(props);

        ObjectProvider<BuildProperties> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(buildProperties);

        AuthController controller = new AuthController(provider, mock(JdbcTemplate.class), "Metro Indonesia &copy;2024");
        var auth = new TestingAuthenticationToken("admin", "pw", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

        Map<String, Object> result = controller.me(auth);

        assertEquals("admin", result.get("username"));
        assertEquals(List.of("ROLE_ADMIN"), result.get("roles"));
        assertEquals("Metro Indonesia &copy;2024", result.get("footerCopyright"));
        String buildTime = String.valueOf(result.get("buildTime"));
        assertTrue(buildTime.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}"), "Unexpected buildTime format: " + buildTime);
    }
}
