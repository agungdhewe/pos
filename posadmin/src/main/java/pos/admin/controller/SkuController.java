package pos.admin.controller;

import pos.admin.entity.SkuEntity;
import pos.admin.repository.SkuRepository;
import java.time.LocalDateTime;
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
@RequestMapping("/api/admin/skus")
public class SkuController {

    private final SkuRepository skuRepository;

    public SkuController(SkuRepository skuRepository) {
        this.skuRepository = skuRepository;
    }

    @GetMapping
    public List<SkuEntity> findAll() {
        return skuRepository.findAll();
    }

    @PostMapping
    public SkuEntity save(@RequestBody SkuEntity sku) {
        sku.setUpdatedAt(LocalDateTime.now());
        if (sku.getSyncVersion() == null) {
            sku.setSyncVersion(1L);
        } else {
            sku.setSyncVersion(sku.getSyncVersion() + 1);
        }
        return skuRepository.save(Objects.requireNonNull(sku));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        skuRepository.deleteById(Objects.requireNonNull(id));
        return ResponseEntity.noContent().build();
    }
}
