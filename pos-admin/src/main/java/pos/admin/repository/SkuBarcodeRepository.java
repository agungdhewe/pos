package pos.admin.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pos.admin.entity.SkuBarcodeEntity;

public interface SkuBarcodeRepository extends JpaRepository<SkuBarcodeEntity, Long> {
    List<SkuBarcodeEntity> findBySkuIdOrderByIsPrimaryDescBarcodeIdAsc(Long skuId);
}
