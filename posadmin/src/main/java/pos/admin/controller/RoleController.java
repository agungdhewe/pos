package pos.admin.controller;

import pos.admin.entity.RoleEntity;
import pos.admin.repository.RoleRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/roles")
public class RoleController {

    private final RoleRepository roleRepository;

    public RoleController(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @GetMapping
    public List<RoleEntity> findAll() {
        return roleRepository.findAll();
    }

    @PostMapping
    public RoleEntity save(@RequestBody RoleEntity role) {
        return roleRepository.save(Objects.requireNonNull(role));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Short id) {
        roleRepository.deleteById(Objects.requireNonNull(id));
        return ResponseEntity.noContent().build();
    }
}
