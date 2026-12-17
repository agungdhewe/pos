package pos.admin.controller;

import pos.admin.entity.PromoEntity;
import pos.admin.repository.PromoRepository;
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
@RequestMapping("/api/admin/promos")
public class PromoController {

    private final PromoRepository promoRepository;

    public PromoController(PromoRepository promoRepository) {
        this.promoRepository = promoRepository;
    }

    @GetMapping
    public List<PromoEntity> findAll() {
        return promoRepository.findAll();
    }

    @PostMapping
    public PromoEntity save(@RequestBody PromoEntity promo) {
        return promoRepository.save(Objects.requireNonNull(promo));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        promoRepository.deleteById(Objects.requireNonNull(id));
        return ResponseEntity.noContent().build();
    }
}
