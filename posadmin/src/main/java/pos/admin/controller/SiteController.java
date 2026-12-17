package pos.admin.controller;

import pos.admin.entity.SiteEntity;
import pos.admin.repository.SiteRepository;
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
@RequestMapping("/api/admin/sites")
public class SiteController {

    private final SiteRepository siteRepository;

    public SiteController(SiteRepository siteRepository) {
        this.siteRepository = siteRepository;
    }

    @GetMapping
    public List<SiteEntity> findAll() {
        return siteRepository.findAll();
    }

    @PostMapping
    public SiteEntity save(@RequestBody SiteEntity site) {
        return siteRepository.save(Objects.requireNonNull(site));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        siteRepository.deleteById(Objects.requireNonNull(id));
        return ResponseEntity.noContent().build();
    }
}
