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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.dto.PageResponse;
import pos.admin.entity.UserEntity;
import pos.admin.repository.UserRepository;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    public UserController(UserRepository userRepository, PasswordEncoder passwordEncoder, JdbcTemplate jdbcTemplate) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<UserRowDto> findAll(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) Short roleId,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Boolean isActive
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(username, fullName, email, roleId, partnerId, unitId, siteId, isActive, params);
        return queryUsers(filterSql + " ORDER BY u.user_id ASC", params.toArray());
    }

    @GetMapping(params = "page")
    public PageResponse<UserRowDto> findPaged(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String fullName,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) Short roleId,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Boolean isActive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(username, fullName, email, roleId, partnerId, unitId, siteId, isActive, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM \"user\" u JOIN role r ON r.role_id = u.role_id WHERE 1=1" + filterSql,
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

        List<UserRowDto> rows = queryUsers(filterSql + " ORDER BY u.user_id ASC LIMIT ? OFFSET ?", dataParams.toArray());
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    private String buildFilterSql(
            String username,
            String fullName,
            String email,
            Short roleId,
            Integer partnerId,
            Integer unitId,
            Integer siteId,
            Boolean isActive,
            List<Object> params
    ) {
        StringBuilder sql = new StringBuilder();
        if (username != null && !username.isBlank()) {
            sql.append(" AND (LOWER(u.username) LIKE LOWER(?) OR LOWER(COALESCE(u.email, '')) LIKE LOWER(?))");
            String kw = "%" + username.trim() + "%";
            params.add(kw);
            params.add(kw);
        }
        if (fullName != null && !fullName.isBlank()) {
            sql.append(" AND LOWER(u.full_name) LIKE LOWER(?)");
            params.add("%" + fullName.trim() + "%");
        }
        if (email != null && !email.isBlank()) {
            sql.append(" AND LOWER(COALESCE(u.email, '')) LIKE LOWER(?)");
            params.add("%" + email.trim() + "%");
        }
        if (roleId != null) {
            sql.append(" AND u.role_id = ?");
            params.add(roleId);
        }
        if (partnerId != null) {
            sql.append(" AND u.partner_id = ?");
            params.add(partnerId);
        }
        if (unitId != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM user_unit uu WHERE uu.user_id = u.user_id AND uu.unit_id = ?)");
            params.add(unitId);
        }
        if (siteId != null) {
            sql.append(" AND EXISTS (SELECT 1 FROM user_site us WHERE us.user_id = u.user_id AND us.site_id = ?)");
            params.add(siteId);
        }
        if (isActive != null) {
            sql.append(" AND u.is_active = ?");
            params.add(isActive);
        }
        return sql.toString();
    }

    private List<UserRowDto> queryUsers(String filterAndOrderSql, Object[] args) {
        Map<Long, List<UserUnitDto>> unitsByUser = new HashMap<>();
        jdbcTemplate.query("""
                SELECT uu.user_id, un.unit_id, un.unit_code, un.unit_name, un.is_active
                FROM user_unit uu
                JOIN unit un ON un.unit_id = uu.unit_id
                ORDER BY un.unit_id ASC
                """, rs -> {
            long uid = rs.getLong("user_id");
            unitsByUser.computeIfAbsent(uid, k -> new ArrayList<>())
                    .add(new UserUnitDto(
                            rs.getInt("unit_id"),
                            rs.getString("unit_code"),
                            rs.getString("unit_name"),
                            rs.getBoolean("is_active")
                    ));
        });

        Map<Long, List<UserSiteDto>> sitesByUser = new HashMap<>();
        jdbcTemplate.query("""
                SELECT us.user_id, s.site_id, s.site_code, s.site_name, s.is_active
                FROM user_site us
                JOIN site s ON s.site_id = us.site_id
                ORDER BY s.site_id ASC
                """, rs -> {
            long uid = rs.getLong("user_id");
            sitesByUser.computeIfAbsent(uid, k -> new ArrayList<>())
                    .add(new UserSiteDto(
                            rs.getInt("site_id"),
                            rs.getString("site_code"),
                            rs.getString("site_name"),
                            rs.getBoolean("is_active")
                    ));
        });

        String sql = """
                SELECT
                    u.user_id,
                    u.username,
                    u.full_name,
                    u.email,
                    u.role_id,
                    r.role_code,
                    r.role_name,
                    u.partner_id,
                    p.partner_name,
                    (u.password_hash IS NOT NULL AND u.password_hash <> '') AS has_password,
                    (u.pin_hash IS NOT NULL AND u.pin_hash <> '') AS has_pin,
                    u.last_login_at,
                    u.created_at,
                    u.updated_at,
                    u.sync_version,
                    u.is_active
                FROM "user" u
                JOIN role r ON r.role_id = u.role_id
                LEFT JOIN partner p ON p.partner_id = u.partner_id
                WHERE 1=1
                """ + filterAndOrderSql;

        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            long userId = rs.getLong("user_id");
            List<UserUnitDto> managedUnits = unitsByUser.getOrDefault(userId, List.of());
            List<Integer> unitIds = managedUnits.stream().map(UserUnitDto::unitId).toList();
            List<UserSiteDto> managedSites = sitesByUser.getOrDefault(userId, List.of());
            List<Integer> siteIds = managedSites.stream().map(UserSiteDto::siteId).toList();
            Timestamp lastLoginTs = rs.getTimestamp("last_login_at");
            Timestamp createdTs = rs.getTimestamp("created_at");
            Timestamp updatedTs = rs.getTimestamp("updated_at");
            return new UserRowDto(
                    userId,
                    rs.getString("username"),
                    rs.getString("full_name"),
                    rs.getString("email"),
                    rs.getShort("role_id"),
                    rs.getString("role_code"),
                    rs.getString("role_name"),
                    rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                    rs.getString("partner_name"),
                    rs.getBoolean("has_password"),
                    rs.getBoolean("has_pin"),
                    lastLoginTs != null ? lastLoginTs.toLocalDateTime() : null,
                    createdTs != null ? createdTs.toLocalDateTime() : null,
                    updatedTs != null ? updatedTs.toLocalDateTime() : null,
                    rs.getLong("sync_version"),
                    rs.getBoolean("is_active"),
                    unitIds,
                    managedUnits,
                    siteIds,
                    managedSites
            );
        }, args);
    }

    @GetMapping("/{id}")
    public UserDetailDto findById(@PathVariable Long id) {
        List<UserRowDto> rows = jdbcTemplate.query("""
                SELECT
                    u.user_id,
                    u.username,
                    u.full_name,
                    u.email,
                    u.role_id,
                    r.role_code,
                    r.role_name,
                    u.partner_id,
                    p.partner_name,
                    (u.password_hash IS NOT NULL AND u.password_hash <> '') AS has_password,
                    (u.pin_hash IS NOT NULL AND u.pin_hash <> '') AS has_pin,
                    u.last_login_at,
                    u.created_at,
                    u.updated_at,
                    u.sync_version,
                    u.is_active
                FROM "user" u
                JOIN role r ON r.role_id = u.role_id
                LEFT JOIN partner p ON p.partner_id = u.partner_id
                WHERE u.user_id = ?
                """, (rs, rowNum) -> {
            Timestamp lastLoginTs = rs.getTimestamp("last_login_at");
            Timestamp createdTs = rs.getTimestamp("created_at");
            Timestamp updatedTs = rs.getTimestamp("updated_at");
            return new UserRowDto(
                    rs.getLong("user_id"),
                    rs.getString("username"),
                    rs.getString("full_name"),
                    rs.getString("email"),
                    rs.getShort("role_id"),
                    rs.getString("role_code"),
                    rs.getString("role_name"),
                    rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                    rs.getString("partner_name"),
                    rs.getBoolean("has_password"),
                    rs.getBoolean("has_pin"),
                    lastLoginTs != null ? lastLoginTs.toLocalDateTime() : null,
                    createdTs != null ? createdTs.toLocalDateTime() : null,
                    updatedTs != null ? updatedTs.toLocalDateTime() : null,
                    rs.getLong("sync_version"),
                    rs.getBoolean("is_active"),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of()
            );
        }, id);

        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pengguna tidak ditemukan");
        }
        UserRowDto base = rows.get(0);

        List<UserUnitDto> units = jdbcTemplate.query("""
                SELECT un.unit_id, un.unit_code, un.unit_name, un.is_active
                FROM user_unit uu
                JOIN unit un ON un.unit_id = uu.unit_id
                WHERE uu.user_id = ?
                ORDER BY un.unit_id ASC
                """, (rs, rowNum) -> new UserUnitDto(
                rs.getInt("unit_id"),
                rs.getString("unit_code"),
                rs.getString("unit_name"),
                rs.getBoolean("is_active")
        ), id);

        List<UserSiteDto> sites = jdbcTemplate.query("""
                SELECT s.site_id, s.site_code, s.site_name, s.is_active
                FROM user_site us
                JOIN site s ON s.site_id = us.site_id
                WHERE us.user_id = ?
                ORDER BY s.site_id ASC
                """, (rs, rowNum) -> new UserSiteDto(
                rs.getInt("site_id"),
                rs.getString("site_code"),
                rs.getString("site_name"),
                rs.getBoolean("is_active")
        ), id);

        Long shiftCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shift WHERE cashier_id = ?", Long.class, id);
        Long txCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sales_tx WHERE cashier_id = ?", Long.class, id);

        return new UserDetailDto(
                base.userId(),
                base.username(),
                base.fullName(),
                base.email(),
                base.roleId(),
                base.roleCode(),
                base.roleName(),
                base.partnerId(),
                base.partnerName(),
                base.hasPassword(),
                base.hasPin(),
                base.lastLoginAt(),
                base.createdAt(),
                base.updatedAt(),
                base.syncVersion(),
                base.isActive(),
                shiftCount != null ? shiftCount : 0L,
                txCount != null ? txCount : 0L,
                units,
                sites
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> save(@RequestBody UserSaveRequest req) {
        if (req.username() == null || req.username().isBlank()
                || req.fullName() == null || req.fullName().isBlank()) {
            return ResponseEntity.badRequest().body("Username dan nama lengkap wajib diisi.");
        }
        if (req.roleId() == null) {
            return ResponseEntity.badRequest().body("Role wajib dipilih.");
        }

        List<String> roleCodes = jdbcTemplate.query(
                "SELECT role_code FROM role WHERE role_id = ?",
                (rs, r) -> rs.getString("role_code"),
                req.roleId()
        );
        String roleCode = !roleCodes.isEmpty() ? roleCodes.getFirst() : null;
        boolean isPartnerRole = roleCode != null
                ? "PARTNER".equalsIgnoreCase(roleCode)
                : (req.roleId() == 4);
        boolean isManagerRole = roleCode != null
                ? "MANAGER".equalsIgnoreCase(roleCode)
                : (req.roleId() == 5);
        if (isPartnerRole && req.partnerId() == null) {
            return ResponseEntity.badRequest().body("Partner wajib dipilih apabila Role pengguna adalah Partner.");
        }
        if (!isPartnerRole && req.partnerId() != null) {
            return ResponseEntity.badRequest().body("Partner tidak boleh diisi apabila Role pengguna bukan Partner.");
        }

        String normalizedEmail = (req.email() != null && !req.email().isBlank()) ? req.email().trim() : null;
        if (normalizedEmail != null && !EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            return ResponseEntity.badRequest().body("Format email tidak valid.");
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

        UserEntity user;
        Long userId = req.userId();
        if (userId != null) {
            user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User ID tidak ditemukan"));
        } else {
            Long nextId = jdbcTemplate.queryForObject(
                    "SELECT GREATEST(nextval('user_id_seq'), COALESCE((SELECT MAX(user_id) + 1 FROM \"user\"), 1))",
                    Long.class
            );
            userId = nextId != null ? nextId : 1L;
            user = new UserEntity();
            user.setUserId(userId);
            user.setCreatedAt(LocalDateTime.now());
        }

        user.setUsername(req.username().trim());
        user.setFullName(req.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setRoleId(req.roleId());
        user.setPartnerId(req.partnerId());
        user.setIsActive(req.isActive() == null || req.isActive());
        user.setUpdatedAt(LocalDateTime.now());

        if (req.passwordHash() != null && !req.passwordHash().isBlank()) {
            String pwd = req.passwordHash();
            user.setPasswordHash(pwd.startsWith("$2a$") ? pwd : passwordEncoder.encode(pwd));
            user.setPasswordChangedAt(LocalDateTime.now());
        }

        if (req.pinHash() != null && !req.pinHash().isBlank()) {
            String pin = req.pinHash();
            user.setPinHash(pin.startsWith("$2a$") ? pin : passwordEncoder.encode(pin));
        }

        Long nextSync = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM \"user\"", Long.class);
        user.setSyncVersion(nextSync != null ? nextSync : 1L);

        try {
            UserEntity saved = userRepository.save(user);
            userRepository.flush();

            jdbcTemplate.update("DELETE FROM user_unit WHERE user_id = ?", userId);
            for (Integer unitId : unitIds) {
                jdbcTemplate.update("INSERT INTO user_unit (user_id, unit_id) VALUES (?, ?)", userId, unitId);
            }

            jdbcTemplate.update("DELETE FROM user_site WHERE user_id = ?", userId);
            for (Integer siteId : siteIds) {
                jdbcTemplate.update("INSERT INTO user_site (user_id, site_id) VALUES (?, ?)", userId, siteId);
            }

            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Username atau email sudah digunakan, atau referensi Role/Partner/Unit/Site tidak valid.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Long id) {
        try {
            userRepository.deleteById(Objects.requireNonNull(id));
            userRepository.flush();
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Pengguna tidak dapat dihapus karena masih direferensikan oleh Shift atau Transaksi.");
        }
    }

    public record UserUnitDto(Integer unitId, String unitCode, String unitName, boolean isActive) {}

    public record UserSiteDto(Integer siteId, String siteCode, String siteName, boolean isActive) {}

    public record UserRowDto(
            Long userId,
            String username,
            String fullName,
            String email,
            Short roleId,
            String roleCode,
            String roleName,
            Integer partnerId,
            String partnerName,
            boolean hasPassword,
            boolean hasPin,
            LocalDateTime lastLoginAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            Long syncVersion,
            boolean isActive,
            List<Integer> unitIds,
            List<UserUnitDto> units,
            List<Integer> siteIds,
            List<UserSiteDto> sites
    ) {}

    public record UserDetailDto(
            Long userId,
            String username,
            String fullName,
            String email,
            Short roleId,
            String roleCode,
            String roleName,
            Integer partnerId,
            String partnerName,
            boolean hasPassword,
            boolean hasPin,
            LocalDateTime lastLoginAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            Long syncVersion,
            boolean isActive,
            long totalShifts,
            long totalSalesTx,
            List<UserUnitDto> units,
            List<UserSiteDto> sites
    ) {}

    public record UserSaveRequest(
            Long userId,
            String username,
            String fullName,
            String email,
            Short roleId,
            Integer partnerId,
            String passwordHash,
            String pinHash,
            Boolean isActive,
            List<Integer> unitIds,
            List<Integer> siteIds
    ) {}
}
