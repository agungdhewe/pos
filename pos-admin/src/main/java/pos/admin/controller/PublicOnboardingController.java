package pos.admin.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.entity.UserEntity;
import pos.admin.repository.UserRepository;
import pos.admin.service.AuditLogService;
import pos.admin.service.PasswordPolicyValidator;
import pos.admin.service.PublicRateLimiter;
import pos.admin.service.TokenUtils;

@RestController
@RequestMapping("/api/public/onboarding")
public class PublicOnboardingController {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{3,30}$");

    private final JdbcTemplate jdbcTemplate;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyValidator passwordPolicyValidator;
    private final AuditLogService auditLogService;
    private final PublicRateLimiter rateLimiter;
    private final SecurityContextRepository securityContextRepository;

    public PublicOnboardingController(
            JdbcTemplate jdbcTemplate,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidator passwordPolicyValidator,
            AuditLogService auditLogService,
            PublicRateLimiter rateLimiter,
            SecurityContextRepository securityContextRepository
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidator = passwordPolicyValidator;
        this.auditLogService = auditLogService;
        this.rateLimiter = rateLimiter;
        this.securityContextRepository = securityContextRepository;
    }

    @GetMapping
    public ResponseEntity<?> getInvitationInfo(@RequestParam String token, HttpServletRequest request) {
        rateLimiter.checkLimit("onboarding-info", rateLimiter.extractClientIp(request), 30, Duration.ofMinutes(5));
        Map<String, Object> inv = findValidPendingInvitation(token, false);
        return ResponseEntity.ok(new OnboardingInfoDto(
                String.valueOf(inv.get("role_name")),
                String.valueOf(inv.get("role_code")),
                inv.get("partner_name") != null ? String.valueOf(inv.get("partner_name")) : null,
                TokenUtils.maskEmail(String.valueOf(inv.get("email"))),
                ((Timestamp) inv.get("expires_at")).toLocalDateTime(),
                passwordPolicyValidator.getMinLength()
        ));
    }

    @GetMapping("/check-username")
    public ResponseEntity<?> checkUsername(
            @RequestParam String token,
            @RequestParam String username,
            HttpServletRequest request
    ) {
        rateLimiter.checkLimit("onboarding-check-username", rateLimiter.extractClientIp(request), 60, Duration.ofMinutes(5));
        findValidPendingInvitation(token, false);

        String trimmed = username != null ? username.trim() : "";
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            return ResponseEntity.ok(Map.of(
                    "available", false,
                    "message", "Username harus 3–30 karakter (huruf, angka, titik, garis bawah, atau tanda hubung, tanpa spasi)."
            ));
        }

        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                Long.class,
                trimmed
        );
        boolean available = count == null || count == 0L;
        return ResponseEntity.ok(Map.of(
                "available", available,
                "message", available ? "Username tersedia." : "Username sudah digunakan."
        ));
    }

    @PostMapping("/complete")
    @Transactional
    public ResponseEntity<?> complete(
            @RequestBody OnboardingCompleteRequest req,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        rateLimiter.checkLimit("onboarding-complete", rateLimiter.extractClientIp(request), 15, Duration.ofMinutes(5));

        if (req.token() == null || req.token().isBlank()) {
            return ResponseEntity.badRequest().body("Token undangan wajib disertakan.");
        }
        String fullName = req.fullName() != null ? req.fullName().trim() : "";
        if (fullName.isEmpty() || fullName.length() > 100) {
            return ResponseEntity.badRequest().body("Nama lengkap wajib diisi (maksimal 100 karakter).");
        }
        String username = req.username() != null ? req.username().trim() : "";
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            return ResponseEntity.badRequest().body("Username harus 3–30 karakter (huruf, angka, titik, _, - tanpa spasi).");
        }
        Optional<String> pwdError = passwordPolicyValidator.validate(req.password());
        if (pwdError.isPresent()) {
            return ResponseEntity.badRequest().body(pwdError.get());
        }

        Map<String, Object> inv = findValidPendingInvitation(req.token(), true);
        long invitationId = ((Number) inv.get("invitation_id")).longValue();
        String email = String.valueOf(inv.get("email"));
        short roleId = ((Number) inv.get("role_id")).shortValue();
        Integer partnerId = inv.get("partner_id") != null ? ((Number) inv.get("partner_id")).intValue() : null;
        String roleCode = String.valueOf(inv.get("role_code")).trim().toUpperCase();
        boolean allowWebLogin = Boolean.TRUE.equals(inv.get("allow_web_login"));

        Long usernameCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                Long.class,
                username
        );
        if (usernameCount != null && usernameCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Username sudah digunakan.");
        }
        Long emailCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"user\" WHERE LOWER(email) = LOWER(?)",
                Long.class,
                email
        );
        if (emailCount != null && emailCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Email sudah terdaftar pada akun lain.");
        }

        Long nextUserId = jdbcTemplate.queryForObject(
                "SELECT GREATEST(nextval('user_id_seq'), COALESCE((SELECT MAX(user_id) + 1 FROM \"user\"), 1))",
                Long.class
        );
        long userId = nextUserId != null ? nextUserId : 1L;
        Long nextSync = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM \"user\"", Long.class);
        long syncVersion = nextSync != null ? nextSync : 1L;

        LocalDateTime now = LocalDateTime.now();
        UserEntity user = new UserEntity();
        user.setUserId(userId);
        user.setUsername(username);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setRoleId(roleId);
        user.setPartnerId(partnerId);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setPasswordChangedAt(now);
        user.setIsActive(true);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user.setSyncVersion(syncVersion);
        if (allowWebLogin) {
            user.setLastLoginAt(now);
        }

        try {
            userRepository.save(user);
            userRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Username atau email sudah digunakan.");
        }

        jdbcTemplate.update(
                """
                INSERT INTO user_unit (user_id, unit_id)
                SELECT ?, unit_id FROM user_invitation_unit WHERE invitation_id = ?
                """,
                userId,
                invitationId
        );
        jdbcTemplate.update(
                """
                INSERT INTO user_site (user_id, site_id)
                SELECT ?, site_id FROM user_invitation_site WHERE invitation_id = ?
                """,
                userId,
                invitationId
        );

        jdbcTemplate.update(
                """
                UPDATE user_invitation
                SET status = 'ACCEPTED', accepted_user_id = ?, accepted_at = CURRENT_TIMESTAMP, updated_at = CURRENT_TIMESTAMP
                WHERE invitation_id = ?
                """,
                userId,
                invitationId
        );

        auditLogService.recordWebAudit(
                userId,
                "USER_ONBOARDED",
                "user",
                String.valueOf(userId),
                "Aktivasi akun mandiri melalui undangan #" + invitationId
        );

        if (allowWebLogin) {
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    username,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + roleCode))
            );
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);

            return ResponseEntity.ok(Map.of(
                    "ok", true,
                    "allowWebLogin", true,
                    "redirectUrl", "/"
            ));
        }

        return ResponseEntity.ok(Map.of(
                "ok", true,
                "allowWebLogin", false,
                "username", username,
                "message", "Akun Anda telah aktif dan siap digunakan untuk login di aplikasi POS Desktop."
        ));
    }

    private Map<String, Object> findValidPendingInvitation(String rawToken, boolean lockRow) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token undangan tidak ditemukan.");
        }
        String tokenHash;
        try {
            tokenHash = TokenUtils.sha256Hex(rawToken);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token undangan tidak valid.");
        }

        String lockClause = lockRow ? " FOR UPDATE OF ui" : "";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT
                    ui.invitation_id,
                    ui.email,
                    ui.role_id,
                    ui.partner_id,
                    ui.status,
                    ui.expires_at,
                    r.role_code,
                    r.role_name,
                    r.allow_web_login,
                    p.partner_name
                FROM user_invitation ui
                JOIN role r ON r.role_id = ui.role_id
                LEFT JOIN partner p ON p.partner_id = ui.partner_id
                WHERE ui.token_hash = ?
                """ + lockClause,
                tokenHash
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Undangan tidak ditemukan atau token tidak valid.");
        }

        Map<String, Object> inv = rows.getFirst();
        String status = String.valueOf(inv.get("status"));
        Timestamp expiresAt = (Timestamp) inv.get("expires_at");
        if ("ACCEPTED".equals(status)) {
            throw new ResponseStatusException(HttpStatus.GONE, "Undangan ini sudah digunakan untuk mengaktifkan akun.");
        }
        if ("REVOKED".equals(status)) {
            throw new ResponseStatusException(HttpStatus.GONE, "Undangan ini telah dibatalkan oleh administrator.");
        }
        if ("EXPIRED".equals(status) || (expiresAt != null && expiresAt.toLocalDateTime().isBefore(LocalDateTime.now()))) {
            if ("PENDING".equals(status)) {
                jdbcTemplate.update(
                        "UPDATE user_invitation SET status = 'EXPIRED', updated_at = CURRENT_TIMESTAMP WHERE invitation_id = ?",
                        inv.get("invitation_id")
                );
            }
            throw new ResponseStatusException(HttpStatus.GONE, "Link undangan telah kedaluwarsa. Hubungi administrator untuk mengirim ulang.");
        }
        return inv;
    }

    public record OnboardingInfoDto(
            String roleName,
            String roleCode,
            String partnerName,
            String maskedEmail,
            LocalDateTime expiresAt,
            int minPasswordLength
    ) {}

    public record OnboardingCompleteRequest(
            String token,
            String fullName,
            String username,
            String password
    ) {}
}
