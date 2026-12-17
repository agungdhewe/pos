package pos.admin.repository;

import pos.admin.entity.SkuEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkuRepository extends JpaRepository<SkuEntity, Long> {
}
