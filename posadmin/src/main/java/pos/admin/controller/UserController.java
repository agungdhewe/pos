package pos.admin.controller;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import pos.admin.entity.UserEntity;
import pos.admin.repository.UserRepository;

@RestController
@RequestMapping("/api/admin/users")
public class UserController {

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
            @RequestParam(required = false) Short roleId,
            @RequestParam(required = false) Boolean isActive
    ) {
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

        StringBuilder sql = new StringBuilder("""
                SELECT
                    u.user_id,
                    u.username,
                    u.full_name,
                    u.role_id,
                    r.role_code,
                    r.role_name,
                    (u.password_hash IS NOT NULL AND u.password_hash <> '') AS has_password,
                    (u.pin_hash IS NOT NULL AND u.pin_hash <> '') AS has_pin,
                    u.last_login_at,
                    u.created_at,
                    u.updated_at,
                    u.sync_version,
                    u.is_active
                FROM "user" u
                JOIN role r ON r.role_id = u.role_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (username != null && !username.isBlank()) {
            sql.append(" AND LOWER(u.username) LIKE LOWER(?)");
            params.add("%" + username.trim() + "%");
        }
        if (fullName != null && !fullName.isBlank()) {
            sql.append(" AND LOWER(u.full_name) LIKE LOWER(?)");
            params.add("%" + fullName.trim() + "%");
        }
        if (roleId != null) {
            sql.append(" AND u.role_id = ?");
            params.add(roleId);
        }
        if (isActive != null) {
            sql.append(" AND u.is_active = ?");
            params.add(isActive);
        }
        sql.append(" ORDER BY u.user_id ASC");

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            long userId = rs.getLong("user_id");
            List<UserUnitDto> managedUnits = unitsByUser.getOrDefault(userId, List.of());
            List<Integer> unitIds = managedUnits.stream().map(UserUnitDto::unitId).toList();
            Timestamp lastLoginTs = rs.getTimestamp("last_login_at");
            Timestamp createdTs = rs.getTimestamp("created_at");
            Timestamp updatedTs = rs.getTimestamp("updated_at");
            return new UserRowDto(
                    userId,
                    rs.getString("username"),
                    rs.getString("full_name"),
                    rs.getShort("role_id"),
                    rs.getString("role_code"),
                    rs.getString("role_name"),
                    rs.getBoolean("has_password"),
                    rs.getBoolean("has_pin"),
                    lastLoginTs != null ? lastLoginTs.toLocalDateTime() : null,
                    createdTs != null ? createdTs.toLocalDateTime() : null,
                    updatedTs != null ? updatedTs.toLocalDateTime() : null,
                    rs.getLong("sync_version"),
                    rs.getBoolean("is_active"),
                    unitIds,
                    managedUnits
            );
        }, params.toArray());
    }

    @GetMapping("/{id}")
    public UserDetailDto findById(@PathVariable Long id) {
        List<UserRowDto> rows = jdbcTemplate.query("""
                SELECT
                    u.user_id,
                    u.username,
                    u.full_name,
                    u.role_id,
                    r.role_code,
                    r.role_name,
                    (u.password_hash IS NOT NULL AND u.password_hash <> '') AS has_password,
                    (u.pin_hash IS NOT NULL AND u.pin_hash <> '') AS has_pin,
                    u.last_login_at,
                    u.created_at,
                    u.updated_at,
                    u.sync_version,
                    u.is_active
                FROM "user" u
                JOIN role r ON r.role_id = u.role_id
                WHERE u.user_id = ?
                """, (rs, rowNum) -> {
            Timestamp lastLoginTs = rs.getTimestamp("last_login_at");
            Timestamp createdTs = rs.getTimestamp("created_at");
            Timestamp updatedTs = rs.getTimestamp("updated_at");
            return new UserRowDto(
                    rs.getLong("user_id"),
                    rs.getString("username"),
                    rs.getString("full_name"),
                    rs.getShort("role_id"),
                    rs.getString("role_code"),
                    rs.getString("role_name"),
                    rs.getBoolean("has_password"),
                    rs.getBoolean("has_pin"),
                    lastLoginTs != null ? lastLoginTs.toLocalDateTime() : null,
                    createdTs != null ? createdTs.toLocalDateTime() : null,
                    updatedTs != null ? updatedTs.toLocalDateTime() : null,
                    rs.getLong("sync_version"),
                    rs.getBoolean("is_active"),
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

        Long shiftCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shift WHERE cashier_id = ?", Long.class, id);
        Long txCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sales_tx WHERE cashier_id = ?", Long.class, id);

        return new UserDetailDto(
                base.userId(),
                base.username(),
                base.fullName(),
                base.roleId(),
                base.roleCode(),
                base.roleName(),
                base.hasPassword(),
                base.hasPin(),
                base.lastLoginAt(),
                base.createdAt(),
                base.updatedAt(),
                base.syncVersion(),
                base.isActive(),
                shiftCount != null ? shiftCount : 0L,
                txCount != null ? txCount : 0L,
                units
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
        user.setRoleId(req.roleId());
        user.setIsActive(req.isActive() == null || req.isActive());
        user.setUpdatedAt(LocalDateTime.now());

        if (req.passwordHash() != null && !req.passwordHash().isBlank()) {
            String pwd = req.passwordHash();
            user.setPasswordHash(pwd.startsWith("$2a$") ? pwd : passwordEncoder.encode(pwd));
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
            List<Integer> unitIds = req.unitIds() != null
                    ? req.unitIds().stream().filter(Objects::nonNull).distinct().toList()
                    : List.of();
            for (Integer unitId : unitIds) {
                jdbcTemplate.update("INSERT INTO user_unit (user_id, unit_id) VALUES (?, ?)", userId, unitId);
            }
            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Username sudah digunakan atau referensi Role/Unit tidak valid.");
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

    public record UserRowDto(
            Long userId,
            String username,
            String fullName,
            Short roleId,
            String roleCode,
            String roleName,
            boolean hasPassword,
            boolean hasPin,
            LocalDateTime lastLoginAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            Long syncVersion,
            boolean isActive,
            List<Integer> unitIds,
            List<UserUnitDto> units
    ) {}

    public record UserDetailDto(
            Long userId,
            String username,
            String fullName,
            Short roleId,
            String roleCode,
            String roleName,
            boolean hasPassword,
            boolean hasPin,
            LocalDateTime lastLoginAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            Long syncVersion,
            boolean isActive,
            long totalShifts,
            long totalSalesTx,
            List<UserUnitDto> units
    ) {}

    public record UserSaveRequest(
            Long userId,
            String username,
            String fullName,
            Short roleId,
            String passwordHash,
            String pinHash,
            Boolean isActive,
            List<Integer> unitIds
    ) {}
}
