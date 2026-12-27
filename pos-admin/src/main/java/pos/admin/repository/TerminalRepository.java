package pos.admin.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import pos.admin.entity.TerminalEntity;

public interface TerminalRepository extends JpaRepository<TerminalEntity, Short> {
    List<TerminalEntity> findBySiteId(Integer siteId);
}
