package pos.admin.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.service.AuditLogService;
import pos.admin.service.EmailOutboxService;
import pos.admin.service.LoginAttemptService;
import pos.admin.service.PasswordPolicyValidator;
import pos.admin.service.PublicRateLimiter;
import pos.admin.service.TokenUtils;

@RestController
@RequestMapping("/api/public/password-reset")
public class PublicPasswordResetController {

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyValidator passwordPolicyValidator;
    private final EmailOutboxService emailOutboxService;
    private final AuditLogService auditLogService;
    private final PublicRateLimiter rateLimiter;
    private final LoginAttemptService loginAttemptService;
    private final int resetTtlMinutes;

    public PublicPasswordResetController(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidator passwordPolicyValidator,
            EmailOutboxService emailOutboxService,
            AuditLogService auditLogService,
            PublicRateLimiter rateLimiter,
            LoginAttemptService loginAttemptService,
            @Value("${app.password-reset.ttl-minutes:45}") int resetTtlMinutes
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidator = passwordPolicyValidator;
        this.emailOutboxService = emailOutboxService;
        this.auditLogService = auditLogService;
        this.rateLimiter = rateLimiter;
        this.loginAttemptService = loginAttemptService;
        this.resetTtlMinutes = Math.max(5, resetTtlMinutes);
    }

    @PostMapping("/lookup")
    public ResponseEntity<?> lookup(@RequestBody LookupRequest req, HttpServletRequest request) {
        String ip = rateLimiter.extractClientIp(request);
        rateLimiter.checkLimit("pwreset-lookup-ip", ip, 15, Duration.ofMinutes(10));

        String username = req.username() != null ? req.username().trim() : "";
        if (username.isEmpty()) {
            return ResponseEntity.badRequest().body("Username wajib diisi.");
        }
        rateLimiter.checkLimit("pwreset-lookup-user", username, 5, Duration.ofMinutes(10));

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT user_id, username, email
                FROM "user"
                WHERE LOWER(username) = LOWER(?)
                  AND is_active = TRUE
                  AND email IS NOT NULL
                  AND TRIM(email) <> ''
                """,
                username
        );
        if (rows.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body("Akun aktif dengan email terdaftar tidak ditemukan.");
        }

        String email = String.valueOf(rows.getFirst().get("email"));
        return ResponseEntity.ok(Map.of(
                "username", String.valueOf(rows.getFirst().get("username")),
                "maskedEmail", TokenUtils.maskEmail(email)
        ));
    }

    @PostMapping("/request")
    @Transactional
    public ResponseEntity<?> requestReset(@RequestBody ResetRequest req, HttpServletRequest request) {
        String ip = rateLimiter.extractClientIp(request);
        rateLimiter.checkLimit("pwreset-req-ip", ip, 10, Duration.ofMinutes(10));

        String username = req.username() != null ? req.username().trim() : "";
        String emailInput = req.email() != null ? req.email().trim() : "";
        if (username.isEmpty() || emailInput.isEmpty()) {
            return ResponseEntity.badRequest().body("Username dan alamat email wajib diisi.");
        }
        rateLimiter.checkLimit("pwreset-req-user", username, 5, Duration.ofMinutes(10));

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT user_id, username, email
                FROM "user"
                WHERE LOWER(username) = LOWER(?)
                  AND is_active = TRUE
                  AND email IS NOT NULL
                  AND TRIM(email) <> ''
                """,
                username
        );
        if (rows.isEmpty()) {
            return ResponseEntity.badRequest().body("Email tidak cocok dengan akun tersebut.");
        }

        Map<String, Object> user = rows.getFirst();
        String registeredEmail = String.valueOf(user.get("email")).trim();
        if (!registeredEmail.equalsIgnoreCase(emailInput)) {
            return ResponseEntity.badRequest().body("Email tidak cocok dengan akun tersebut.");
        }

        long userId = ((Number) user.get("user_id")).longValue();
        String canonicalUsername = String.valueOf(user.get("username"));

        // Nonaktifkan seluruh token reset aktif sebelumnya milik user ini
        jdbcTemplate.update(
                "UPDATE password_reset_token SET used_at = CURRENT_TIMESTAMP WHERE user_id = ? AND used_at IS NULL",
                userId
        );

        String rawToken = TokenUtils.generateRawToken();
        String tokenHash = TokenUtils.sha256Hex(rawToken);
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(resetTtlMinutes);

        Long nextResetId = jdbcTemplate.queryForObject("SELECT nextval('password_reset_id_seq')", Long.class);
        long resetId = nextResetId != null ? nextResetId : 1L;
        jdbcTemplate.update(
                """
                INSERT INTO password_reset_token (reset_id, user_id, token_hash, expires_at, request_ip, created_at)
                VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                """,
                resetId,
                userId,
                tokenHash,
                Timestamp.valueOf(expiresAt),
                ip
        );

        emailOutboxService.enqueuePasswordResetLink(registeredEmail, canonicalUsername, rawToken, resetTtlMinutes);

        return ResponseEntity.ok(Map.of(
                "ok", true,
                "message", "Link reset password telah dikirim ke email terdaftar Anda."
        ));
    }

    @GetMapping("/validate")
    public ResponseEntity<?> validateToken(@RequestParam String token, HttpServletRequest request) {
        rateLimiter.checkLimit("pwreset-validate", rateLimiter.extractClientIp(request), 30, Duration.ofMinutes(5));
        Map<String, Object> tokenRow = findValidResetToken(token, false);
        return ResponseEntity.ok(Map.of(
                "valid", true,
                "expiresAt", ((Timestamp) tokenRow.get("expires_at")).toLocalDateTime(),
                "minPasswordLength", passwordPolicyValidator.getMinLength()
        ));
    }

    @PostMapping("/confirm")
    @Transactional
    public ResponseEntity<?> confirm(@RequestBody ResetConfirmRequest req, HttpServletRequest request) {
        rateLimiter.checkLimit("pwreset-confirm", rateLimiter.extractClientIp(request), 15, Duration.ofMinutes(10));

        if (req.token() == null || req.token().isBlank()) {
            return ResponseEntity.badRequest().body("Token reset password tidak ditemukan.");
        }
        if (req.newPassword() == null || !req.newPassword().equals(req.confirmPassword())) {
            return ResponseEntity.badRequest().body("Konfirmasi password tidak cocok.");
        }
        Optional<String> pwdError = passwordPolicyValidator.validate(req.newPassword());
        if (pwdError.isPresent()) {
            return ResponseEntity.badRequest().body(pwdError.get());
        }

        Map<String, Object> tokenRow = findValidResetToken(req.token(), true);
        long resetId = ((Number) tokenRow.get("reset_id")).longValue();
        long userId = ((Number) tokenRow.get("user_id")).longValue();

        Long nextSync = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM \"user\"", Long.class);
        long syncVersion = nextSync != null ? nextSync : 1L;

        jdbcTemplate.update(
                """
                UPDATE "user"
                SET password_hash = ?, password_changed_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP, sync_version = ?
                WHERE user_id = ?
                """,
                passwordEncoder.encode(req.newPassword()),
                syncVersion,
                userId
        );

        jdbcTemplate.update(
                "UPDATE password_reset_token SET used_at = CURRENT_TIMESTAMP WHERE reset_id = ?",
                resetId
        );

        auditLogService.recordWebAudit(
                userId,
                "PASSWORD_RESET",
                "user",
                String.valueOf(userId),
                "Reset password melalui tautan email"
        );

        String resetUsername = tokenRow.get("username") != null ? String.valueOf(tokenRow.get("username")) : null;
        loginAttemptService.reset(resetUsername, rateLimiter.extractClientIp(request));

        return ResponseEntity.ok(Map.of(
                "ok", true,
                "redirectUrl", "/login.html?reset=success"
        ));
    }

    private Map<String, Object> findValidResetToken(String rawToken, boolean lockRow) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token reset password tidak ditemukan.");
        }
        String tokenHash;
        try {
            tokenHash = TokenUtils.sha256Hex(rawToken);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token reset password tidak valid.");
        }

        String lockClause = lockRow ? " FOR UPDATE OF prt" : "";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT prt.reset_id, prt.user_id, prt.expires_at, prt.used_at, u.is_active, u.username
                FROM password_reset_token prt
                JOIN "user" u ON u.user_id = prt.user_id
                WHERE prt.token_hash = ?
                """ + lockClause,
                tokenHash
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Link reset password tidak valid.");
        }
        Map<String, Object> row = rows.getFirst();
        if (row.get("used_at") != null) {
            throw new ResponseStatusException(HttpStatus.GONE, "Link reset password sudah pernah digunakan.");
        }
        Timestamp expiresAt = (Timestamp) row.get("expires_at");
        if (expiresAt == null || expiresAt.toLocalDateTime().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Link reset password telah kedaluwarsa.");
        }
        if (!Boolean.TRUE.equals(row.get("is_active"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Akun pengguna tidak aktif.");
        }
        return row;
    }

    public record LookupRequest(String username) {}

    public record ResetRequest(String username, String email) {}

    public record ResetConfirmRequest(String token, String newPassword, String confirmPassword) {}
}
