package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import pos.admin.service.AuditLogService;
import pos.admin.service.EmailOutboxService;
import pos.admin.service.PasswordPolicyValidator;
import pos.admin.service.PublicRateLimiter;

class ProfileAndOutboxTest {

    @Test
    @SuppressWarnings("unchecked")
    void getProfileReturnsAuthenticatedUserProfileWithUnitsAndSites() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), eq("budi"))).thenReturn(List.of(Map.of(
                "user_id", 10L,
                "username", "budi",
                "full_name", "Budi Santoso",
                "email", "budi@example.com",
                "role_code", "SUPERVISOR",
                "role_name", "Supervisor",
                "last_login_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 28, 10, 0)),
                "password_changed_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 20, 9, 30))
        )));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(10L)))
                .thenReturn(List.of(new ProfileController.ProfileUnitDto(1, "U01", "Unit 1")))
                .thenReturn(List.of(new ProfileController.ProfileSiteDto(2, "S02", "Site 2")));

        ObjectProvider<StringRedisTemplate> redisProvider = mock(ObjectProvider.class);
        when(redisProvider.getIfAvailable()).thenReturn(null);

        ProfileController controller = new ProfileController(
                jdbc,
                mock(TransactionTemplate.class),
                new BCryptPasswordEncoder(),
                new PasswordPolicyValidator(8),
                mock(AuditLogService.class),
                mock(EmailOutboxService.class),
                new PublicRateLimiter(redisProvider)
        );

        var auth = new TestingAuthenticationToken("budi", "pw", "ROLE_SUPERVISOR");
        ProfileController.ProfileDto dto = controller.getProfile(auth);

        assertEquals("budi", dto.username());
        assertEquals("Budi Santoso", dto.fullName());
        assertEquals(1, dto.units().size());
        assertEquals(1, dto.sites().size());
        assertEquals(8, dto.minPasswordLength());
    }

    @Test
    @SuppressWarnings("unchecked")
    void resetPasswordValidatesOldPasswordAuditsEnqueuesOutboxAndLogsOut() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        String oldHash = encoder.encode("OldPass123!");

        when(jdbc.queryForList(anyString(), eq("budi"))).thenReturn(List.of(Map.of(
                "user_id", 10L,
                "username", "budi",
                "full_name", "Budi Santoso",
                "email", "budi@example.com",
                "password_hash", oldHash,
                "is_active", true
        )));
        when(jdbc.queryForObject(eq("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM \"user\""), eq(Long.class)))
                .thenReturn(7L);

        TransactionTemplate txTemplate = new TransactionTemplate();
        TransactionTemplate mockTx = mock(TransactionTemplate.class);
        org.mockito.Mockito.doAnswer(inv -> {
            java.util.function.Consumer<TransactionStatus> action = inv.getArgument(0);
            action.accept(mock(TransactionStatus.class));
            return null;
        }).when(mockTx).executeWithoutResult(any());

        AuditLogService auditLogService = mock(AuditLogService.class);
        EmailOutboxService outboxService = mock(EmailOutboxService.class);
        ObjectProvider<StringRedisTemplate> redisProvider = mock(ObjectProvider.class);
        when(redisProvider.getIfAvailable()).thenReturn(null);

        ProfileController controller = new ProfileController(
                jdbc,
                mockTx,
                encoder,
                new PasswordPolicyValidator(8),
                auditLogService,
                outboxService,
                new PublicRateLimiter(redisProvider)
        );

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getRemoteAddr()).thenReturn("10.0.0.5");
        HttpSession session = mock(HttpSession.class);
        when(req.getSession(false)).thenReturn(session);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        var auth = new TestingAuthenticationToken("budi", "pw", "ROLE_SUPERVISOR");

        ResponseEntity<?> wrongOld = controller.resetPassword(
                new ProfileController.ProfileResetPasswordRequest("WrongPass1!", "NewPass123!", "NewPass123!"),
                auth,
                req,
                resp
        );
        assertEquals(HttpStatus.BAD_REQUEST, wrongOld.getStatusCode());
        verify(outboxService, never()).enqueuePasswordChanged(anyString(), anyString(), anyString(), any());

        ResponseEntity<?> samePwd = controller.resetPassword(
                new ProfileController.ProfileResetPasswordRequest("OldPass123!", "OldPass123!", "OldPass123!"),
                auth,
                req,
                resp
        );
        assertEquals(HttpStatus.BAD_REQUEST, samePwd.getStatusCode());

        ResponseEntity<?> ok = controller.resetPassword(
                new ProfileController.ProfileResetPasswordRequest("OldPass123!", "NewPass123!", "NewPass123!"),
                auth,
                req,
                resp
        );
        assertEquals(HttpStatus.OK, ok.getStatusCode());
        assertEquals("/login.html?passwordChanged=success", ((Map<?, ?>) ok.getBody()).get("redirectUrl"));
        verify(auditLogService).recordWebAudit(eq(10L), eq("PASSWORD_CHANGED"), eq("user"), eq("10"), anyString());
        verify(outboxService).enqueuePasswordChanged(eq("budi@example.com"), eq("budi"), eq("Budi Santoso"), any(LocalDateTime.class));
        verify(session).invalidate();
    }

    @Test
    void emailOutboxServiceEnqueuesWithoutPlaintextPassword() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(eq("SELECT nextval('email_outbox_id_seq')"), eq(Long.class))).thenReturn(99L);

        EmailOutboxService service = new EmailOutboxService(jdbc, new ObjectMapper());
        service.enqueuePasswordChanged("budi@example.com", "budi", "Budi Santoso", LocalDateTime.of(2026, 12, 28, 11, 0));

        verify(jdbc).update(
                anyString(),
                eq(99L),
                eq("budi@example.com"),
                eq("Notifikasi Perubahan Password Akun POS Admin"),
                argThatContains("budi")
        );
    }

    private static String argThatContains(String token) {
        return org.mockito.ArgumentMatchers.argThat(s -> s != null && s.contains(token));
    }
}
