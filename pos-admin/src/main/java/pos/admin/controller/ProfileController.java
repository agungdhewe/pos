package pos.admin.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.service.AuditLogService;
import pos.admin.service.EmailOutboxService;
import pos.admin.service.PasswordPolicyValidator;
import pos.admin.service.PublicRateLimiter;

@RestController
@RequestMapping("/api/admin/profile")
public class ProfileController {

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyValidator passwordPolicyValidator;
    private final AuditLogService auditLogService;
    private final EmailOutboxService emailOutboxService;
    private final PublicRateLimiter rateLimiter;

    public ProfileController(
            JdbcTemplate jdbcTemplate,
            TransactionTemplate transactionTemplate,
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidator passwordPolicyValidator,
            AuditLogService auditLogService,
            EmailOutboxService emailOutboxService,
            PublicRateLimiter rateLimiter
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidator = passwordPolicyValidator;
        this.auditLogService = auditLogService;
        this.emailOutboxService = emailOutboxService;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping
    public ProfileDto getProfile(Authentication authentication) {
        String currentUsername = requireUsername(authentication);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT
                    u.user_id,
                    u.username,
                    u.full_name,
                    u.email,
                    r.role_code,
                    r.role_name,
                    u.partner_id,
                    p.partner_name,
                    u.last_login_at,
                    u.password_changed_at
                FROM "user" u
                JOIN role r ON r.role_id = u.role_id
                LEFT JOIN partner p ON p.partner_id = u.partner_id
                WHERE LOWER(u.username) = LOWER(?)
                """,
                currentUsername
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Profil pengguna tidak ditemukan.");
        }
        Map<String, Object> row = rows.getFirst();
        long userId = ((Number) row.get("user_id")).longValue();

        List<ProfileUnitDto> units = jdbcTemplate.query(
                """
                SELECT un.unit_id, un.unit_code, un.unit_name
                FROM user_unit uu
                JOIN unit un ON un.unit_id = uu.unit_id
                WHERE uu.user_id = ?
                ORDER BY un.unit_id ASC
                """,
                (rs, rowNum) -> new ProfileUnitDto(
                        rs.getInt("unit_id"),
                        rs.getString("unit_code"),
                        rs.getString("unit_name")
                ),
                userId
        );

        List<ProfileSiteDto> sites = jdbcTemplate.query(
                """
                SELECT s.site_id, s.site_code, s.site_name
                FROM user_site us
                JOIN site s ON s.site_id = us.site_id
                WHERE us.user_id = ?
                ORDER BY s.site_id ASC
                """,
                (rs, rowNum) -> new ProfileSiteDto(
                        rs.getInt("site_id"),
                        rs.getString("site_code"),
                        rs.getString("site_name")
                ),
                userId
        );

        Timestamp lastLoginTs = (Timestamp) row.get("last_login_at");
        Timestamp pwdChangedTs = (Timestamp) row.get("password_changed_at");

        return new ProfileDto(
                userId,
                String.valueOf(row.get("username")),
                String.valueOf(row.get("full_name")),
                row.get("email") != null ? String.valueOf(row.get("email")) : null,
                String.valueOf(row.get("role_code")),
                String.valueOf(row.get("role_name")),
                row.get("partner_id") != null ? ((Number) row.get("partner_id")).intValue() : null,
                row.get("partner_name") != null ? String.valueOf(row.get("partner_name")) : null,
                lastLoginTs != null ? lastLoginTs.toLocalDateTime() : null,
                pwdChangedTs != null ? pwdChangedTs.toLocalDateTime() : null,
                units,
                sites,
                passwordPolicyValidator.getMinLength()
        );
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(
            @RequestBody ProfileResetPasswordRequest req,
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        String currentUsername = requireUsername(authentication);
        String ip = rateLimiter.extractClientIp(request);
        rateLimiter.checkLimit("profile-reset-ip", ip, 15, Duration.ofMinutes(10));
        rateLimiter.checkLimit("profile-reset-user", currentUsername, 10, Duration.ofMinutes(10));

        if (req.oldPassword() == null || req.oldPassword().isEmpty()) {
            return ResponseEntity.badRequest().body("Password lama wajib diisi.");
        }
        if (req.newPassword() == null || !req.newPassword().equals(req.confirmPassword())) {
            return ResponseEntity.badRequest().body("Konfirmasi password baru tidak cocok.");
        }
        Optional<String> pwdErr = passwordPolicyValidator.validate(req.newPassword());
        if (pwdErr.isPresent()) {
            return ResponseEntity.badRequest().body(pwdErr.get());
        }
        if (req.oldPassword().equals(req.newPassword())) {
            return ResponseEntity.badRequest().body("Password baru tidak boleh sama dengan password lama.");
        }

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT user_id, username, full_name, email, password_hash, is_active
                FROM "user"
                WHERE LOWER(username) = LOWER(?)
                """,
                currentUsername
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Akun pengguna tidak ditemukan.");
        }
        Map<String, Object> user = rows.getFirst();
        if (!Boolean.TRUE.equals(user.get("is_active"))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Akun pengguna tidak aktif.");
        }
        String existingHash = user.get("password_hash") != null ? String.valueOf(user.get("password_hash")) : "";
        if (existingHash.isEmpty() || !passwordEncoder.matches(req.oldPassword(), existingHash)) {
            return ResponseEntity.badRequest().body("Password lama tidak sesuai.");
        }

        long userId = ((Number) user.get("user_id")).longValue();
        String canonicalUsername = String.valueOf(user.get("username"));
        String fullName = user.get("full_name") != null ? String.valueOf(user.get("full_name")) : canonicalUsername;
        String email = user.get("email") != null ? String.valueOf(user.get("email")).trim() : null;
        String newHash = passwordEncoder.encode(req.newPassword());
        LocalDateTime changedAt = LocalDateTime.now();

        transactionTemplate.executeWithoutResult(status -> {
            Long nextSync = jdbcTemplate.queryForObject(
                    "SELECT COALESCE(MAX(sync_version), 0) + 1 FROM \"user\"",
                    Long.class
            );
            long syncVersion = nextSync != null ? nextSync : 1L;

            jdbcTemplate.update(
                    """
                    UPDATE "user"
                    SET password_hash = ?, password_changed_at = ?, updated_at = CURRENT_TIMESTAMP, sync_version = ?
                    WHERE user_id = ?
                    """,
                    newHash,
                    Timestamp.valueOf(changedAt),
                    syncVersion,
                    userId
            );

            auditLogService.recordWebAudit(
                    userId,
                    "PASSWORD_CHANGED",
                    "user",
                    String.valueOf(userId),
                    "Self reset password via My Profile"
            );

            if (email != null && !email.isBlank()) {
                emailOutboxService.enqueuePasswordChanged(email, canonicalUsername, fullName, changedAt);
            }
        });

        new SecurityContextLogoutHandler().logout(request, response, authentication);

        return ResponseEntity.ok(Map.of(
                "ok", true,
                "redirectUrl", "/login.html?passwordChanged=success"
        ));
    }

    private String requireUsername(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesi tidak valid.");
        }
        return authentication.getName();
    }

    public record ProfileUnitDto(Integer unitId, String unitCode, String unitName) {}

    public record ProfileSiteDto(Integer siteId, String siteCode, String siteName) {}

    public record ProfileDto(
            Long userId,
            String username,
            String fullName,
            String email,
            String roleCode,
            String roleName,
            Integer partnerId,
            String partnerName,
            LocalDateTime lastLoginAt,
            LocalDateTime passwordChangedAt,
            List<ProfileUnitDto> units,
            List<ProfileSiteDto> sites,
            int minPasswordLength
    ) {}

    public record ProfileResetPasswordRequest(
            String oldPassword,
            String newPassword,
            String confirmPassword
    ) {}
}
