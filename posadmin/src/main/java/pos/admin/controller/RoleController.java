package pos.admin.controller;

import pos.admin.entity.RoleEntity;
import pos.admin.repository.RoleRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pos.admin.dto.PageResponse;

@RestController
@RequestMapping("/api/admin/roles")
public class RoleController {

    private final RoleRepository roleRepository;

    public RoleController(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @GetMapping
    public List<RoleEntity> findAll() {
        return roleRepository.findAll(Sort.by(Sort.Direction.ASC, "roleId"));
    }

    @GetMapping(params = "page")
    public PageResponse<RoleEntity> findPaged(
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
        return new PageResponse<>(result.getContent(), safePage, safeSize, totalElements, totalPages);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public RoleEntity save(@RequestBody RoleEntity role) {
        return roleRepository.save(Objects.requireNonNull(role));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Short id) {
        roleRepository.deleteById(Objects.requireNonNull(id));
        return ResponseEntity.noContent().build();
    }
}
