package pos.admin.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.dto.PageResponse;
import pos.admin.entity.RoleEntity;
import pos.admin.repository.RoleRepository;

@RestController
@RequestMapping("/api/admin/roles")
public class RoleController {

    private final RoleRepository roleRepository;
    private final JdbcTemplate jdbcTemplate;

    public RoleController(RoleRepository roleRepository, JdbcTemplate jdbcTemplate) {
        this.roleRepository = roleRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<RoleDto> findAll() {
        List<RoleEntity> roles = roleRepository.findAll(Sort.by(Sort.Direction.ASC, "roleId"));
        return toRoleDtos(roles);
    }

    @GetMapping(params = "page")
    public PageResponse<RoleDto> findPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        long totalElements = roleRepository.count();
        int totalPages = PageResponse.calcTotalPages(totalElements, safeSize);
        int safePage = PageResponse.clampPage(page, totalPages);
        Page<RoleEntity> result = roleRepository.findAll(
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "roleId"))
        );
        return new PageResponse<>(toRoleDtos(result.getContent()), safePage, safeSize, totalElements, totalPages);
    }

    @PutMapping("/{id}/permissions")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public RoleDto updatePermissions(@PathVariable Short id, @RequestBody RolePermissionsRequest req) {
        RoleEntity role = roleRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role tidak ditemukan"));

        if ("ADMIN".equalsIgnoreCase(role.getRoleCode())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Hak akses role ADMIN bersifat permanen (semua menu & akses aktif) dan tidak dapat diubah."
            );
        }

        boolean allowWebLogin = Boolean.TRUE.equals(req.allowWebLogin());
        boolean allowViewItemCost = Boolean.TRUE.equals(req.allowViewItemCost());

        role.setAllowWebLogin(allowWebLogin);
        role.setAllowViewItemCost(allowViewItemCost);
        RoleEntity saved = roleRepository.save(role);

        List<String> menuKeys = req.menuKeys() != null
                ? req.menuKeys().stream()
                        .filter(Objects::nonNull)
                        .map(String::trim)
                        .filter(s -> !s.isBlank())
                        .distinct()
                        .toList()
                : List.of();

        jdbcTemplate.update("DELETE FROM role_menu WHERE role_id = ?", id);
        for (String menuKey : menuKeys) {
            jdbcTemplate.update("INSERT INTO role_menu (role_id, menu_key) VALUES (?, ?)", id, menuKey);
        }

        return new RoleDto(
                saved.getRoleId(),
                saved.getRoleCode(),
                saved.getRoleName(),
                Boolean.TRUE.equals(saved.getAllowWebLogin()),
                Boolean.TRUE.equals(saved.getAllowViewItemCost()),
                menuKeys
        );
    }

    private List<RoleDto> toRoleDtos(List<RoleEntity> roles) {
        Map<Short, List<String>> menusByRole = new HashMap<>();
        jdbcTemplate.query("SELECT role_id, menu_key FROM role_menu ORDER BY menu_key ASC", rs -> {
            short rid = rs.getShort("role_id");
            menusByRole.computeIfAbsent(rid, k -> new ArrayList<>()).add(rs.getString("menu_key"));
        });
        return roles.stream()
                .map(r -> new RoleDto(
                        r.getRoleId(),
                        r.getRoleCode(),
                        r.getRoleName(),
                        Boolean.TRUE.equals(r.getAllowWebLogin()),
                        Boolean.TRUE.equals(r.getAllowViewItemCost()),
                        menusByRole.getOrDefault(r.getRoleId(), List.of())
                ))
                .toList();
    }

    public record RoleDto(
            Short roleId,
            String roleCode,
            String roleName,
            boolean allowWebLogin,
            boolean allowViewItemCost,
            List<String> menuKeys
    ) {}

    public record RolePermissionsRequest(
            Boolean allowWebLogin,
            Boolean allowViewItemCost,
            List<String> menuKeys
    ) {}
}
