package pos.admin.repository;

import pos.admin.entity.TerminalEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TerminalRepository extends JpaRepository<TerminalEntity, Short> {
}
