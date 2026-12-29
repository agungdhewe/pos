package pos.admin.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.sql.Timestamp;
import java.time.Duration;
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
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.entity.UserEntity;
import pos.admin.repository.UserRepository;
import pos.admin.service.AuditLogService;
import pos.admin.service.EmailOutboxService;
import pos.admin.service.LoginAttemptService;
import pos.admin.service.PasswordPolicyValidator;
import pos.admin.service.PublicRateLimiter;
import pos.admin.service.TokenUtils;

class OnboardingAndPasswordResetTest {

    @Test
    void tokenUtilsGeneratesUniqueTokensAndMasksEmails() {
        String t1 = TokenUtils.generateRawToken();
        String t2 = TokenUtils.generateRawToken();
        assertNotEquals(t1, t2);
        String h1 = TokenUtils.sha256Hex(t1);
        assertEquals(64, h1.length());
        assertEquals("b***o@c***.co.id", TokenUtils.maskEmail("budi.santoso@company.co.id"));
        assertEquals("a***@b***.com", TokenUtils.maskEmail("a@b.com"));
    }

    @Test
    void passwordPolicyValidatorEnforcesAllRules() {
        PasswordPolicyValidator validator = new PasswordPolicyValidator(8);
        assertTrue(validator.validate("Abcd123!").isEmpty());
        assertTrue(validator.validate("Ab1!").isPresent());
        assertTrue(validator.validate("abcd123!").isPresent());
        assertTrue(validator.validate("ABCD123!").isPresent());
        assertTrue(validator.validate("Abcdefg!").isPresent());
        assertTrue(validator.validate("Abcd1234").isPresent());
        assertTrue(validator.validate("Abcd 123!").isPresent());
    }

    @Test
    @SuppressWarnings("unchecked")
    void rateLimiterBlocksAfterExceedingThreshold() {
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        PublicRateLimiter limiter = new PublicRateLimiter(provider);

        limiter.checkLimit("test", "127.0.0.1", 2, Duration.ofMinutes(1));
        limiter.checkLimit("test", "127.0.0.1", 2, Duration.ofMinutes(1));
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> limiter.checkLimit("test", "127.0.0.1", 2, Duration.ofMinutes(1))
        );
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void inviteCreateValidatesAndSendsEmailAndAudits() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        EmailOutboxService emailOutboxService = mock(EmailOutboxService.class);
        AuditLogService auditLogService = mock(AuditLogService.class);

        when(jdbc.queryForList(anyString(), eq((short) 4)))
                .thenReturn(List.of(Map.of("role_id", (short) 4, "role_code", "PARTNER", "role_name", "Partner")));
        when(jdbc.query(eq("SELECT partner_name FROM partner WHERE partner_id = ?"), any(RowMapper.class), eq(10)))
                .thenReturn(List.of("PT Mitra"));
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM \"user\" WHERE LOWER(email) = LOWER(?)"), eq(Long.class), eq("mitra@example.com")))
                .thenReturn(0L);
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM user_invitation WHERE LOWER(email) = LOWER(?) AND status = 'PENDING'"), eq(Long.class), eq("mitra@example.com")))
                .thenReturn(0L);
        when(jdbc.query(eq("SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)"), any(RowMapper.class), eq("admin")))
                .thenReturn(List.of(1L));
        when(jdbc.queryForObject(eq("SELECT nextval('user_invitation_id_seq')"), eq(Long.class)))
                .thenReturn(55L);

        UserInvitationController controller = new UserInvitationController(jdbc, emailOutboxService, auditLogService, 48);
        var auth = new TestingAuthenticationToken("admin", "pw", "ROLE_ADMIN");

        ResponseEntity<?> badPartner = controller.create(
                new UserInvitationController.InviteCreateRequest("mitra@example.com", (short) 4, null, List.of(), List.of()),
                auth
        );
        assertEquals(HttpStatus.BAD_REQUEST, badPartner.getStatusCode());

        ResponseEntity<?> created = controller.create(
                new UserInvitationController.InviteCreateRequest("mitra@example.com", (short) 4, 10, List.of(), List.of()),
                auth
        );
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        verify(emailOutboxService).enqueueUserInvitation(eq("mitra@example.com"), eq("Partner"), eq("PT Mitra"), anyString(), eq(48));
        verify(auditLogService).recordWebAudit(eq(1L), eq("USER_INVITED"), eq("user_invitation"), eq("55"), anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void publicOnboardingCompletesAndCreatesUserAndSession() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        UserRepository userRepo = mock(UserRepository.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        ObjectProvider<StringRedisTemplate> redisProvider = mock(ObjectProvider.class);
        when(redisProvider.getIfAvailable()).thenReturn(null);
        PublicRateLimiter rateLimiter = new PublicRateLimiter(redisProvider);
        SecurityContextRepository secRepo = mock(SecurityContextRepository.class);

        String rawToken = TokenUtils.generateRawToken();
        String tokenHash = TokenUtils.sha256Hex(rawToken);
        when(jdbc.queryForList(anyString(), eq(tokenHash))).thenReturn(List.of(Map.of(
                "invitation_id", 77L,
                "email", "newuser@example.com",
                "role_id", (short) 2,
                "role_code", "SUPERVISOR",
                "role_name", "Supervisor",
                "allow_web_login", true,
                "status", "PENDING",
                "expires_at", Timestamp.valueOf(LocalDateTime.now().plusHours(12))
        )));
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM \"user\" WHERE LOWER(username) = LOWER(?)"), eq(Long.class), eq("budi.s")))
                .thenReturn(0L);
        when(jdbc.queryForObject(eq("SELECT COUNT(*) FROM \"user\" WHERE LOWER(email) = LOWER(?)"), eq(Long.class), eq("newuser@example.com")))
                .thenReturn(0L);
        when(jdbc.queryForObject(eq("SELECT GREATEST(nextval('user_id_seq'), COALESCE((SELECT MAX(user_id) + 1 FROM \"user\"), 1))"), eq(Long.class)))
                .thenReturn(101L);
        when(jdbc.queryForObject(eq("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM \"user\""), eq(Long.class)))
                .thenReturn(5L);
        when(userRepo.save(any(UserEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        PublicOnboardingController controller = new PublicOnboardingController(
                jdbc,
                userRepo,
                new BCryptPasswordEncoder(),
                new PasswordPolicyValidator(8),
                auditLogService,
                rateLimiter,
                secRepo
        );

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getRemoteAddr()).thenReturn("10.0.0.1");
        HttpServletResponse resp = mock(HttpServletResponse.class);

        ResponseEntity<?> res = controller.complete(
                new PublicOnboardingController.OnboardingCompleteRequest(rawToken, "Budi Santoso", "budi.s", "StrongPass1!"),
                req,
                resp
        );
        assertEquals(HttpStatus.OK, res.getStatusCode());
        Map<String, Object> body = (Map<String, Object>) res.getBody();
        assertTrue(Boolean.TRUE.equals(body.get("allowWebLogin")));
        verify(auditLogService).recordWebAudit(eq(101L), eq("USER_ONBOARDED"), eq("user"), eq("101"), anyString());
        verify(secRepo).saveContext(any(), eq(req), eq(resp));
    }

    @Test
    @SuppressWarnings("unchecked")
    void passwordResetLookupRequestAndConfirmWork() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        EmailOutboxService emailOutboxService = mock(EmailOutboxService.class);
        AuditLogService auditLogService = mock(AuditLogService.class);
        ObjectProvider<StringRedisTemplate> redisProvider = mock(ObjectProvider.class);
        when(redisProvider.getIfAvailable()).thenReturn(null);
        PublicRateLimiter rateLimiter = new PublicRateLimiter(redisProvider);
        LoginAttemptService loginAttemptService = new LoginAttemptService(redisProvider, 5, 5);

        PublicPasswordResetController controller = new PublicPasswordResetController(
                jdbc,
                new BCryptPasswordEncoder(),
                new PasswordPolicyValidator(8),
                emailOutboxService,
                auditLogService,
                rateLimiter,
                loginAttemptService,
                45
        );

        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getRemoteAddr()).thenReturn("10.0.0.2");

        when(jdbc.queryForList(anyString(), eq("budi.s"))).thenReturn(List.of(Map.of(
                "user_id", 101L,
                "username", "budi.s",
                "email", "budi.santoso@company.co.id"
        )));

        ResponseEntity<?> lookupRes = controller.lookup(new PublicPasswordResetController.LookupRequest("budi.s"), req);
        assertEquals(HttpStatus.OK, lookupRes.getStatusCode());
        assertEquals("b***o@c***.co.id", ((Map<?, ?>) lookupRes.getBody()).get("maskedEmail"));

        ResponseEntity<?> wrongEmail = controller.requestReset(
                new PublicPasswordResetController.ResetRequest("budi.s", "salah@company.co.id"),
                req
        );
        assertEquals(HttpStatus.BAD_REQUEST, wrongEmail.getStatusCode());

        when(jdbc.queryForObject(eq("SELECT nextval('password_reset_id_seq')"), eq(Long.class))).thenReturn(77L);
        ResponseEntity<?> okResetReq = controller.requestReset(
                new PublicPasswordResetController.ResetRequest("budi.s", "budi.santoso@company.co.id"),
                req
        );
        assertEquals(HttpStatus.OK, okResetReq.getStatusCode());
        verify(emailOutboxService).enqueuePasswordResetLink(
                eq("budi.santoso@company.co.id"),
                eq("budi.s"),
                anyString(),
                eq(45)
        );

        String rawToken = TokenUtils.generateRawToken();
        String tokenHash = TokenUtils.sha256Hex(rawToken);
        when(jdbc.queryForList(anyString(), eq(tokenHash))).thenReturn(List.of(Map.of(
                "reset_id", 9L,
                "user_id", 101L,
                "expires_at", Timestamp.valueOf(LocalDateTime.now().plusMinutes(30)),
                "is_active", true
        )));
        when(jdbc.queryForObject(eq("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM \"user\""), eq(Long.class)))
                .thenReturn(6L);

        ResponseEntity<?> confirmRes = controller.confirm(
                new PublicPasswordResetController.ResetConfirmRequest(rawToken, "NewPass123!", "NewPass123!"),
                req
        );
        assertEquals(HttpStatus.OK, confirmRes.getStatusCode());
        assertEquals("/login.html?reset=success", ((Map<?, ?>) confirmRes.getBody()).get("redirectUrl"));
        verify(auditLogService).recordWebAudit(eq(101L), eq("PASSWORD_RESET"), eq("user"), eq("101"), anyString());
    }
}
