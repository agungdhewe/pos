package pos.admin.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pos.admin.entity.SkuEntity;

public interface SkuRepository extends JpaRepository<SkuEntity, Long> {

    @Query("""
            SELECT s FROM SkuEntity s
            WHERE (:brandId IS NULL OR s.brandId = :brandId)
              AND (:q IS NULL OR :q = ''
                   OR LOWER(COALESCE(s.skuName, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(s.productCode, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR EXISTS (
                       SELECT 1 FROM SkuBarcodeEntity b
                       WHERE b.skuId = s.skuId
                         AND LOWER(b.barcode) LIKE LOWER(CONCAT('%', :q, '%'))
                   ))
            ORDER BY s.skuId ASC
            """)
    List<SkuEntity> searchSkus(@Param("q") String q, @Param("brandId") Integer brandId);

    @Query("SELECT DISTINCT s.brandId FROM SkuEntity s WHERE s.brandId IS NOT NULL ORDER BY s.brandId ASC")
    List<Integer> findDistinctBrandIds();
}
