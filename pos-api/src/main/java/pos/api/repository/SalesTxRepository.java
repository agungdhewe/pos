package pos.api.repository;

import pos.api.entity.SalesTxEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SalesTxRepository extends JpaRepository<SalesTxEntity, Long> {
}
