package pos.admin.controller;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.dto.PageResponse;
import pos.admin.service.AuditLogService;
import pos.admin.service.EmailOutboxService;
import pos.admin.service.TokenUtils;

@RestController
@RequestMapping("/api/admin/users/invitations")
@PreAuthorize("hasRole('ADMIN')")
public class UserInvitationController {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final JdbcTemplate jdbcTemplate;
    private final EmailOutboxService emailOutboxService;
    private final AuditLogService auditLogService;
    private final int inviteTtlHours;

    public UserInvitationController(
            JdbcTemplate jdbcTemplate,
            EmailOutboxService emailOutboxService,
            AuditLogService auditLogService,
            @Value("${app.onboarding.invite-ttl-hours:48}") int inviteTtlHours
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.emailOutboxService = emailOutboxService;
        this.auditLogService = auditLogService;
        this.inviteTtlHours = Math.max(1, inviteTtlHours);
    }

    @GetMapping
    public List<InvitationRowDto> findAll(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) Short roleId,
            @RequestParam(required = false) Integer partnerId
    ) {
        expireStalePendingInvitations();
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(status, email, roleId, partnerId, params);
        return queryInvitations(filterSql + " ORDER BY ui.invitation_id DESC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<InvitationRowDto> findPaged(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) Short roleId,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        expireStalePendingInvitations();
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(status, email, roleId, partnerId, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_invitation ui WHERE 1=1" + filterSql,
                Long.class,
                filterParams.toArray()
        );
        long totalElements = countRes != null ? countRes : 0L;
        int totalPages = PageResponse.calcTotalPages(totalElements, safeSize);
        int safePage = PageResponse.clampPage(page, totalPages);
        long offset = (long) safePage * safeSize;

        List<Object> dataParams = new ArrayList<>(filterParams);
        dataParams.add(safeSize);
        dataParams.add(offset);

        List<InvitationRowDto> rows = queryInvitations(
                filterSql + " ORDER BY ui.invitation_id DESC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> create(@RequestBody InviteCreateRequest req, Authentication authentication) {
        String normalizedEmail = req.email() != null ? req.email().trim() : "";
        if (normalizedEmail.isEmpty() || !EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            return ResponseEntity.badRequest().body("Format email tidak valid.");
        }
        if (req.roleId() == null) {
            return ResponseEntity.badRequest().body("Role wajib dipilih.");
        }

        List<Map<String, Object>> roleRows = jdbcTemplate.queryForList(
                "SELECT role_id, role_code, role_name FROM role WHERE role_id = ?",
                req.roleId()
        );
        if (roleRows.isEmpty()) {
            return ResponseEntity.badRequest().body("Role tidak ditemukan.");
        }
        String roleCode = String.valueOf(roleRows.getFirst().get("role_code"));
        String roleName = String.valueOf(roleRows.getFirst().get("role_name"));
        boolean isPartnerRole = "PARTNER".equalsIgnoreCase(roleCode);
        boolean isManagerRole = "MANAGER".equalsIgnoreCase(roleCode);

        if (isPartnerRole && req.partnerId() == null) {
            return ResponseEntity.badRequest().body("Partner wajib dipilih apabila Role undangan adalah Partner.");
        }
        if (!isPartnerRole && req.partnerId() != null) {
            return ResponseEntity.badRequest().body("Partner tidak boleh diisi apabila Role undangan bukan Partner.");
        }

        String partnerName = null;
        if (req.partnerId() != null) {
            List<String> partnerNames = jdbcTemplate.query(
                    "SELECT partner_name FROM partner WHERE partner_id = ?",
                    (rs, r) -> rs.getString("partner_name"),
                    req.partnerId()
            );
            if (partnerNames.isEmpty()) {
                return ResponseEntity.badRequest().body("Partner tidak ditemukan.");
            }
            partnerName = partnerNames.getFirst();
        }

        Long existingUserCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"user\" WHERE LOWER(email) = LOWER(?)",
                Long.class,
                normalizedEmail
        );
        if (existingUserCount != null && existingUserCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Email tersebut sudah terdaftar pada akun pengguna.");
        }

        expireStalePendingInvitations();
        Long activeInviteCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_invitation WHERE LOWER(email) = LOWER(?) AND status = 'PENDING'",
                Long.class,
                normalizedEmail
        );
        if (activeInviteCount != null && activeInviteCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Masih ada undangan aktif (PENDING) untuk email tersebut. Gunakan Resend atau Revoke.");
        }

        List<Integer> unitIds = (!isManagerRole && req.unitIds() != null)
                ? req.unitIds().stream().filter(Objects::nonNull).distinct().toList()
                : List.of();
        List<Integer> siteIds = req.siteIds() != null
                ? req.siteIds().stream().filter(Objects::nonNull).distinct().toList()
                : List.of();

        if (!unitIds.isEmpty() && !siteIds.isEmpty()) {
            String unitPlaceholders = String.join(",", Collections.nCopies(unitIds.size(), "?"));
            String sitePlaceholders = String.join(",", Collections.nCopies(siteIds.size(), "?"));
            String siteUnitSql = "SELECT DISTINCT site_id FROM site_unit WHERE unit_id IN ("
                    + unitPlaceholders + ") AND site_id IN (" + sitePlaceholders + ")";
            List<Object> siteUnitParams = new ArrayList<>(unitIds.size() + siteIds.size());
            siteUnitParams.addAll(unitIds);
            siteUnitParams.addAll(siteIds);
            Set<Integer> validSiteSet = new HashSet<>(
                    jdbcTemplate.query(siteUnitSql, (rs, r) -> rs.getInt("site_id"), siteUnitParams.toArray())
            );
            if (!validSiteSet.containsAll(siteIds)) {
                return ResponseEntity.badRequest()
                        .body("Site yang dipilih harus termasuk dalam cakupan Unit Bisnis yang dipilih.");
            }
        }

        Long adminUserId = resolveCurrentUserId(authentication);
        String rawToken = TokenUtils.generateRawToken();
        String tokenHash = TokenUtils.sha256Hex(rawToken);
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(inviteTtlHours);

        Long nextId = jdbcTemplate.queryForObject("SELECT nextval('user_invitation_id_seq')", Long.class);
        long invitationId = nextId != null ? nextId : 1L;

        jdbcTemplate.update(
                """
                INSERT INTO user_invitation (
                    invitation_id, email, role_id, partner_id, token_hash, status, expires_at, invited_by, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, 'PENDING', ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                invitationId,
                normalizedEmail,
                req.roleId(),
                req.partnerId(),
                tokenHash,
                Timestamp.valueOf(expiresAt),
                adminUserId
        );

        for (Integer unitId : unitIds) {
            jdbcTemplate.update(
                    "INSERT INTO user_invitation_unit (invitation_id, unit_id) VALUES (?, ?)",
                    invitationId,
                    unitId
            );
        }
        for (Integer siteId : siteIds) {
            jdbcTemplate.update(
                    "INSERT INTO user_invitation_site (invitation_id, site_id) VALUES (?, ?)",
                    invitationId,
                    siteId
            );
        }

        emailOutboxService.enqueueUserInvitation(normalizedEmail, roleName, partnerName, rawToken, inviteTtlHours);
        auditLogService.recordWebAudit(
                adminUserId,
                "USER_INVITED",
                "user_invitation",
                String.valueOf(invitationId),
                "Undangan dikirim ke " + normalizedEmail + " (" + roleCode + ")"
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "invitationId", invitationId,
                "email", normalizedEmail,
                "status", "PENDING",
                "expiresAt", expiresAt
        ));
    }

    @PostMapping("/{id}/resend")
    @Transactional
    public ResponseEntity<?> resend(@PathVariable Long id, Authentication authentication) {
        expireStalePendingInvitations();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT ui.invitation_id, ui.email, ui.status, r.role_name, r.role_code, p.partner_name
                FROM user_invitation ui
                JOIN role r ON r.role_id = ui.role_id
                LEFT JOIN partner p ON p.partner_id = ui.partner_id
                WHERE ui.invitation_id = ?
                """,
                id
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Undangan tidak ditemukan.");
        }
        Map<String, Object> inv = rows.getFirst();
        String status = String.valueOf(inv.get("status"));
        if ("ACCEPTED".equals(status) || "REVOKED".equals(status)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Undangan dengan status " + status + " tidak dapat dikirim ulang.");
        }

        String email = String.valueOf(inv.get("email"));
        Long existingUserCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"user\" WHERE LOWER(email) = LOWER(?)",
                Long.class,
                email
        );
        if (existingUserCount != null && existingUserCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Email tersebut sudah terdaftar pada akun pengguna.");
        }

        String rawToken = TokenUtils.generateRawToken();
        String tokenHash = TokenUtils.sha256Hex(rawToken);
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(inviteTtlHours);

        jdbcTemplate.update(
                """
                UPDATE user_invitation
                SET token_hash = ?, status = 'PENDING', expires_at = ?, updated_at = CURRENT_TIMESTAMP
                WHERE invitation_id = ?
                """,
                tokenHash,
                Timestamp.valueOf(expiresAt),
                id
        );

        String roleName = String.valueOf(inv.get("role_name"));
        String partnerName = inv.get("partner_name") != null ? String.valueOf(inv.get("partner_name")) : null;
        emailOutboxService.enqueueUserInvitation(email, roleName, partnerName, rawToken, inviteTtlHours);

        Long adminUserId = resolveCurrentUserId(authentication);
        auditLogService.recordWebAudit(
                adminUserId,
                "USER_INVITE_RESENT",
                "user_invitation",
                String.valueOf(id),
                "Undangan dikirim ulang ke " + email
        );

        return ResponseEntity.ok(Map.of(
                "invitationId", id,
                "status", "PENDING",
                "expiresAt", expiresAt
        ));
    }

    @PostMapping("/{id}/revoke")
    @Transactional
    public ResponseEntity<?> revoke(@PathVariable Long id, Authentication authentication) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT invitation_id, email, status FROM user_invitation WHERE invitation_id = ?",
                id
        );
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Undangan tidak ditemukan.");
        }
        Map<String, Object> inv = rows.getFirst();
        String status = String.valueOf(inv.get("status"));
        if (!"PENDING".equals(status)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Hanya undangan berstatus PENDING yang dapat dibatalkan.");
        }

        jdbcTemplate.update(
                "UPDATE user_invitation SET status = 'REVOKED', updated_at = CURRENT_TIMESTAMP WHERE invitation_id = ?",
                id
        );

        Long adminUserId = resolveCurrentUserId(authentication);
        auditLogService.recordWebAudit(
                adminUserId,
                "USER_INVITE_REVOKED",
                "user_invitation",
                String.valueOf(id),
                "Undangan dibatalkan untuk " + inv.get("email")
        );

        return ResponseEntity.ok(Map.of("invitationId", id, "status", "REVOKED"));
    }

    private void expireStalePendingInvitations() {
        jdbcTemplate.update(
                """
                UPDATE user_invitation
                SET status = 'EXPIRED', updated_at = CURRENT_TIMESTAMP
                WHERE status = 'PENDING' AND expires_at <= CURRENT_TIMESTAMP
                """
        );
    }

    private Long resolveCurrentUserId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sesi tidak valid.");
        }
        List<Long> ids = jdbcTemplate.query(
                "SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                (rs, r) -> rs.getLong("user_id"),
                authentication.getName()
        );
        if (ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Akun admin tidak ditemukan.");
        }
        return ids.getFirst();
    }

    private String buildFilterSql(
            String status,
            String email,
            Short roleId,
            Integer partnerId,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder();
        if (status != null && !status.isBlank()) {
            sql.append(" AND ui.status = ?");
            params.add(status.trim().toUpperCase());
        }
        if (email != null && !email.isBlank()) {
            sql.append(" AND LOWER(ui.email) LIKE LOWER(?)");
            params.add("%" + email.trim() + "%");
        }
        if (roleId != null) {
            sql.append(" AND ui.role_id = ?");
            params.add(roleId);
        }
        if (partnerId != null) {
            sql.append(" AND ui.partner_id = ?");
            params.add(partnerId);
        }
        return sql.toString();
    }

    private List<InvitationRowDto> queryInvitations(String filterAndOrderSql, Object[] args) {
        Map<Long, List<String>> unitCodesByInv = new HashMap<>();
        jdbcTemplate.query(
                """
                SELECT uiu.invitation_id, un.unit_code
                FROM user_invitation_unit uiu
                JOIN unit un ON un.unit_id = uiu.unit_id
                ORDER BY un.unit_id ASC
                """,
                rs -> {
                    unitCodesByInv.computeIfAbsent(rs.getLong("invitation_id"), k -> new ArrayList<>())
                            .add(rs.getString("unit_code"));
                }
        );

        Map<Long, List<String>> siteCodesByInv = new HashMap<>();
        jdbcTemplate.query(
                """
                SELECT uis.invitation_id, s.site_code
                FROM user_invitation_site uis
                JOIN site s ON s.site_id = uis.site_id
                ORDER BY s.site_id ASC
                """,
                rs -> {
                    siteCodesByInv.computeIfAbsent(rs.getLong("invitation_id"), k -> new ArrayList<>())
                            .add(rs.getString("site_code"));
                }
        );

        String sql = """
                SELECT
                    ui.invitation_id,
                    ui.email,
                    ui.role_id,
                    r.role_code,
                    r.role_name,
                    ui.partner_id,
                    p.partner_name,
                    ui.status,
                    ui.expires_at,
                    inv.username AS invited_by_username,
                    acc.username AS accepted_username,
                    ui.accepted_at,
                    ui.created_at,
                    eo.status AS email_status
                FROM user_invitation ui
                JOIN role r ON r.role_id = ui.role_id
                LEFT JOIN partner p ON p.partner_id = ui.partner_id
                LEFT JOIN "user" inv ON inv.user_id = ui.invited_by
                LEFT JOIN "user" acc ON acc.user_id = ui.accepted_user_id
                LEFT JOIN LATERAL (
                    SELECT o.status
                    FROM email_outbox o
                    WHERE o.template_type = 'USER_INVITATION'
                      AND LOWER(o.recipient_email) = LOWER(ui.email)
                    ORDER BY o.outbox_id DESC
                    LIMIT 1
                ) eo ON TRUE
                WHERE 1=1
                """ + filterAndOrderSql;

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            long id = rs.getLong("invitation_id");
            Timestamp expiresTs = rs.getTimestamp("expires_at");
            Timestamp acceptedTs = rs.getTimestamp("accepted_at");
            Timestamp createdTs = rs.getTimestamp("created_at");
            return new InvitationRowDto(
                    id,
                    rs.getString("email"),
                    rs.getShort("role_id"),
                    rs.getString("role_code"),
                    rs.getString("role_name"),
                    rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                    rs.getString("partner_name"),
                    rs.getString("status"),
                    expiresTs != null ? expiresTs.toLocalDateTime() : null,
                    rs.getString("invited_by_username"),
                    rs.getString("accepted_username"),
                    acceptedTs != null ? acceptedTs.toLocalDateTime() : null,
                    createdTs != null ? createdTs.toLocalDateTime() : null,
                    unitCodesByInv.getOrDefault(id, List.of()),
                    siteCodesByInv.getOrDefault(id, List.of()),
                    rs.getString("email_status")
            );
        }, args);
    }

    public record InviteCreateRequest(
            String email,
            Short roleId,
            Integer partnerId,
            List<Integer> unitIds,
            List<Integer> siteIds
    ) {}

    public record InvitationRowDto(
            Long invitationId,
            String email,
            Short roleId,
            String roleCode,
            String roleName,
            Integer partnerId,
            String partnerName,
            String status,
            LocalDateTime expiresAt,
            String invitedByUsername,
            String acceptedUsername,
            LocalDateTime acceptedAt,
            LocalDateTime createdAt,
            List<String> unitCodes,
            List<String> siteCodes,
            String emailStatus
    ) {}
}
