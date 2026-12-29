package pos.admin.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.service.AuditLogService;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class MenuSidebarController {

    private static final Pattern ICON_PATTERN = Pattern.compile("^bi-[a-z0-9-]+$");

    private final JdbcTemplate jdbcTemplate;
    private final AuditLogService auditLogService;

    public MenuSidebarController(JdbcTemplate jdbcTemplate, AuditLogService auditLogService) {
        this.jdbcTemplate = jdbcTemplate;
        this.auditLogService = auditLogService;
    }

    @GetMapping("/menus")
    public List<MenuItemDto> findAllMenus() {
        Map<String, List<Short>> rolesByMenuKey = new HashMap<>();
        jdbcTemplate.query(
                "SELECT menu_key, role_id FROM role_menu ORDER BY role_id ASC",
                rs -> {
                    rolesByMenuKey.computeIfAbsent(rs.getString("menu_key"), k -> new ArrayList<>())
                            .add(rs.getShort("role_id"));
                }
        );

        return jdbcTemplate.query(
                """
                SELECT
                    m.menu_id,
                    m.menu_key,
                    m.menu_label,
                    m.icon_class,
                    m.group_id,
                    mg.group_code,
                    mg.group_name,
                    m.sort_order,
                    m.is_admin_mandatory,
                    m.is_active
                FROM menu_item m
                LEFT JOIN menu_group mg ON mg.group_id = m.group_id
                ORDER BY
                    CASE WHEN m.group_id IS NULL THEN 0 ELSE 1 END ASC,
                    COALESCE(mg.sort_order, 0) ASC,
                    COALESCE(mg.group_id, 0) ASC,
                    m.sort_order ASC,
                    m.menu_id ASC
                """,
                (rs, rowNum) -> {
                    String menuKey = rs.getString("menu_key");
                    return new MenuItemDto(
                            rs.getShort("menu_id"),
                            menuKey,
                            rs.getString("menu_label"),
                            rs.getString("icon_class"),
                            rs.getObject("group_id") != null ? rs.getShort("group_id") : null,
                            rs.getString("group_code"),
                            rs.getString("group_name"),
                            rs.getShort("sort_order"),
                            rs.getBoolean("is_admin_mandatory"),
                            rs.getBoolean("is_active"),
                            rolesByMenuKey.getOrDefault(menuKey, List.of())
                    );
                }
        );
    }

    @PutMapping("/menus/{menuId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> updateMenu(
            @PathVariable Short menuId,
            @RequestBody MenuUpdateRequest req,
            Authentication authentication
    ) {
        List<Map<String, Object>> existingRows = jdbcTemplate.queryForList(
                "SELECT menu_id, menu_key, is_admin_mandatory FROM menu_item WHERE menu_id = ?",
                menuId
        );
        if (existingRows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Menu tidak ditemukan.");
        }
        Map<String, Object> existing = existingRows.getFirst();
        String menuKey = String.valueOf(existing.get("menu_key"));
        boolean isMandatory = Boolean.TRUE.equals(existing.get("is_admin_mandatory"));

        String label = req.menuLabel() != null ? req.menuLabel().trim() : "";
        if (label.isEmpty() || label.length() > 80) {
            return ResponseEntity.badRequest().body("Label menu wajib diisi (maksimal 80 karakter).");
        }

        String icon = normalizeAndValidateIcon(req.iconClass());
        if (req.iconClass() != null && !req.iconClass().isBlank() && icon == null) {
            return ResponseEntity.badRequest().body("Format icon tidak valid (harus pola bi-nama-icon).");
        }

        if (req.groupId() != null) {
            Long grpCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM menu_group WHERE group_id = ?",
                    Long.class,
                    req.groupId()
            );
            if (grpCount == null || grpCount == 0) {
                return ResponseEntity.badRequest().body("Kelompok menu tidak ditemukan.");
            }
        }

        boolean isActive = req.isActive() == null || req.isActive();
        short sortOrder = req.sortOrder() != null ? req.sortOrder() : (short) 100;
        List<Short> roleIds = req.roleIds() != null
                ? req.roleIds().stream().filter(Objects::nonNull).distinct().toList()
                : List.of();

        if (isMandatory) {
            if (!isActive) {
                return ResponseEntity.badRequest()
                        .body("Menu mandatori ADMIN tidak dapat dinonaktifkan.");
            }
            Short adminRoleId = findAdminRoleId();
            if (adminRoleId != null && !roleIds.contains(adminRoleId)) {
                return ResponseEntity.badRequest()
                        .body("Menu mandatori ADMIN wajib selalu memiliki akses untuk role ADMIN.");
            }
        }

        jdbcTemplate.update(
                """
                UPDATE menu_item
                SET menu_label = ?, icon_class = ?, group_id = ?, sort_order = ?, is_active = ?
                WHERE menu_id = ?
                """,
                label,
                icon,
                req.groupId(),
                sortOrder,
                isActive,
                menuId
        );

        jdbcTemplate.update("DELETE FROM role_menu WHERE menu_key = ?", menuKey);
        for (Short roleId : roleIds) {
            jdbcTemplate.update("INSERT INTO role_menu (role_id, menu_key) VALUES (?, ?)", roleId, menuKey);
        }

        Long adminUserId = resolveCurrentUserId(authentication);
        auditLogService.recordWebAudit(
                adminUserId,
                "MENU_ITEM_UPDATED",
                "menu_item",
                String.valueOf(menuId),
                "Update menu " + menuKey + " (" + label + ")"
        );

        return ResponseEntity.ok(Map.of("ok", true, "menuId", menuId, "menuKey", menuKey));
    }

    @PutMapping("/menus/reorder")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> reorderMenus(
            @RequestBody MenuReorderRequest req,
            Authentication authentication
    ) {
        if (req.items() == null || req.items().isEmpty()) {
            return ResponseEntity.badRequest().body("Daftar urutan menu tidak boleh kosong.");
        }

        for (MenuReorderItem item : req.items()) {
            if (item.menuId() == null || item.sortOrder() == null) {
                return ResponseEntity.badRequest().body("Setiap item reorder wajib memiliki menuId dan sortOrder.");
            }
            if (item.groupId() != null) {
                Long grpCount = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM menu_group WHERE group_id = ?",
                        Long.class,
                        item.groupId()
                );
                if (grpCount == null || grpCount == 0) {
                    return ResponseEntity.badRequest().body("Kelompok menu #" + item.groupId() + " tidak ditemukan.");
                }
            }
            int updated = jdbcTemplate.update(
                    "UPDATE menu_item SET group_id = ?, sort_order = ? WHERE menu_id = ?",
                    item.groupId(),
                    item.sortOrder(),
                    item.menuId()
            );
            if (updated == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Menu #" + item.menuId() + " tidak ditemukan.");
            }
        }

        Long adminUserId = resolveCurrentUserId(authentication);
        auditLogService.recordWebAudit(
                adminUserId,
                "MENU_REORDERED",
                "menu_item",
                "batch",
                "Reorder " + req.items().size() + " menu sidebar"
        );

        return ResponseEntity.ok(Map.of("ok", true, "updatedCount", req.items().size()));
    }

    @GetMapping("/menu-groups")
    public List<MenuGroupDto> findAllGroups() {
        return jdbcTemplate.query(
                """
                SELECT
                    mg.group_id,
                    mg.group_code,
                    mg.group_name,
                    mg.icon_class,
                    mg.sort_order,
                    mg.is_collapsible,
                    mg.default_expanded,
                    mg.is_active,
                    COUNT(m.menu_id) AS menu_count
                FROM menu_group mg
                LEFT JOIN menu_item m ON m.group_id = mg.group_id
                GROUP BY mg.group_id, mg.group_code, mg.group_name, mg.icon_class,
                         mg.sort_order, mg.is_collapsible, mg.default_expanded, mg.is_active
                ORDER BY mg.sort_order ASC, mg.group_id ASC
                """,
                (rs, rowNum) -> new MenuGroupDto(
                        rs.getShort("group_id"),
                        rs.getString("group_code"),
                        rs.getString("group_name"),
                        rs.getString("icon_class"),
                        rs.getShort("sort_order"),
                        rs.getBoolean("is_collapsible"),
                        rs.getBoolean("default_expanded"),
                        rs.getBoolean("is_active"),
                        rs.getLong("menu_count")
                )
        );
    }

    @PostMapping("/menu-groups")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> saveGroup(
            @RequestBody MenuGroupSaveRequest req,
            Authentication authentication
    ) {
        String groupCode = req.groupCode() != null ? req.groupCode().trim().toUpperCase() : "";
        String groupName = req.groupName() != null ? req.groupName().trim() : "";
        if (groupCode.isEmpty() || groupCode.length() > 30) {
            return ResponseEntity.badRequest().body("Kode kelompok wajib diisi (maksimal 30 karakter).");
        }
        if (groupName.isEmpty() || groupName.length() > 60) {
            return ResponseEntity.badRequest().body("Nama kelompok wajib diisi (maksimal 60 karakter).");
        }
        String icon = normalizeAndValidateIcon(req.iconClass());
        if (req.iconClass() != null && !req.iconClass().isBlank() && icon == null) {
            return ResponseEntity.badRequest().body("Format icon tidak valid (harus pola bi-nama-icon).");
        }

        short sortOrder = req.sortOrder() != null ? req.sortOrder() : (short) 100;
        boolean isCollapsible = req.isCollapsible() == null || req.isCollapsible();
        boolean defaultExpanded = Boolean.TRUE.equals(req.defaultExpanded());
        boolean isActive = req.isActive() == null || req.isActive();

        try {
            short savedId;
            if (req.groupId() != null) {
                int updated = jdbcTemplate.update(
                        """
                        UPDATE menu_group
                        SET group_code = ?, group_name = ?, icon_class = ?, sort_order = ?,
                            is_collapsible = ?, default_expanded = ?, is_active = ?
                        WHERE group_id = ?
                        """,
                        groupCode,
                        groupName,
                        icon,
                        sortOrder,
                        isCollapsible,
                        defaultExpanded,
                        isActive,
                        req.groupId()
                );
                if (updated == 0) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Kelompok menu tidak ditemukan.");
                }
                savedId = req.groupId();
            } else {
                Long nextId = jdbcTemplate.queryForObject("SELECT nextval('menu_group_id_seq')", Long.class);
                savedId = nextId != null ? nextId.shortValue() : (short) 1;
                jdbcTemplate.update(
                        """
                        INSERT INTO menu_group (
                            group_id, group_code, group_name, icon_class, sort_order,
                            is_collapsible, default_expanded, is_active
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                        savedId,
                        groupCode,
                        groupName,
                        icon,
                        sortOrder,
                        isCollapsible,
                        defaultExpanded,
                        isActive
                );
            }

            Long adminUserId = resolveCurrentUserId(authentication);
            auditLogService.recordWebAudit(
                    adminUserId,
                    "MENU_GROUP_SAVED",
                    "menu_group",
                    String.valueOf(savedId),
                    "Simpan kelompok menu " + groupCode + " (" + groupName + ")"
            );

            return ResponseEntity.ok(Map.of("ok", true, "groupId", savedId, "groupCode", groupCode));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode kelompok menu sudah digunakan.");
        }
    }

    @DeleteMapping("/menu-groups/{groupId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> deleteGroup(@PathVariable Short groupId, Authentication authentication) {
        Long menuCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM menu_item WHERE group_id = ?",
                Long.class,
                groupId
        );
        if (menuCount != null && menuCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kelompok tidak dapat dihapus karena masih memiliki " + menuCount + " menu. Pindahkan menu terlebih dahulu.");
        }

        int deleted = jdbcTemplate.update("DELETE FROM menu_group WHERE group_id = ?", groupId);
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Kelompok menu tidak ditemukan.");
        }

        Long adminUserId = resolveCurrentUserId(authentication);
        auditLogService.recordWebAudit(
                adminUserId,
                "MENU_GROUP_DELETED",
                "menu_group",
                String.valueOf(groupId),
                "Hapus kelompok menu #" + groupId
        );

        return ResponseEntity.noContent().build();
    }

    private static String normalizeAndValidateIcon(String rawIcon) {
        if (rawIcon == null || rawIcon.isBlank()) return null;
        String trimmed = rawIcon.trim();
        return ICON_PATTERN.matcher(trimmed).matches() ? trimmed : null;
    }

    private Short findAdminRoleId() {
        List<Short> ids = jdbcTemplate.query(
                "SELECT role_id FROM role WHERE UPPER(role_code) = 'ADMIN' ORDER BY role_id ASC",
                (rs, r) -> rs.getShort("role_id")
        );
        return ids.isEmpty() ? null : ids.getFirst();
    }

    private Long resolveCurrentUserId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return null;
        List<Long> ids = jdbcTemplate.query(
                "SELECT user_id FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                (rs, r) -> rs.getLong("user_id"),
                authentication.getName()
        );
        return ids.isEmpty() ? null : ids.getFirst();
    }

    public record MenuItemDto(
            Short menuId,
            String menuKey,
            String menuLabel,
            String iconClass,
            Short groupId,
            String groupCode,
            String groupName,
            Short sortOrder,
            boolean isAdminMandatory,
            boolean isActive,
            List<Short> roleIds
    ) {}

    public record MenuUpdateRequest(
            String menuLabel,
            String iconClass,
            Short groupId,
            Short sortOrder,
            Boolean isActive,
            List<Short> roleIds
    ) {}

    public record MenuReorderItem(Short menuId, Short groupId, Short sortOrder) {}

    public record MenuReorderRequest(List<MenuReorderItem> items) {}

    public record MenuGroupDto(
            Short groupId,
            String groupCode,
            String groupName,
            String iconClass,
            Short sortOrder,
            boolean isCollapsible,
            boolean defaultExpanded,
            boolean isActive,
            long menuCount
    ) {}

    public record MenuGroupSaveRequest(
            Short groupId,
            String groupCode,
            String groupName,
            String iconClass,
            Short sortOrder,
            Boolean isCollapsible,
            Boolean defaultExpanded,
            Boolean isActive
    ) {}
}
