package pos.admin.controller;

import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/units")
public class UnitController {

    private final JdbcTemplate jdbcTemplate;

    public UnitController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<UnitDto> findAll() {
        return jdbcTemplate.query("""
                SELECT
                    u.unit_id,
                    u.unit_code,
                    u.unit_name,
                    u.description,
                    u.is_active,
                    u.sync_version,
                    COALESCE(bc.brand_count, 0) AS total_brands,
                    COALESCE(sc.site_count, 0) AS total_sites,
                    COALESCE(uc.user_count, 0) AS total_users
                FROM unit u
                LEFT JOIN (SELECT unit_id, COUNT(*) AS brand_count FROM brand GROUP BY unit_id) bc ON bc.unit_id = u.unit_id
                LEFT JOIN (SELECT unit_id, COUNT(*) AS site_count FROM site GROUP BY unit_id) sc ON sc.unit_id = u.unit_id
                LEFT JOIN (SELECT unit_id, COUNT(*) AS user_count FROM user_unit GROUP BY unit_id) uc ON uc.unit_id = u.unit_id
                ORDER BY u.unit_id ASC
                """, (rs, rowNum) -> new UnitDto(
                rs.getInt("unit_id"),
                rs.getString("unit_code"),
                rs.getString("unit_name"),
                rs.getString("description"),
                rs.getBoolean("is_active"),
                rs.getLong("sync_version"),
                rs.getLong("total_brands"),
                rs.getLong("total_sites"),
                rs.getLong("total_users")
        ));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> save(@RequestBody UnitRequest req) {
        if (req.unitCode() == null || req.unitCode().isBlank()
                || req.unitName() == null || req.unitName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode unit dan nama unit wajib diisi.");
        }
        String code = req.unitCode().trim();
        String name = req.unitName().trim();
        if (name.length() > 90) {
            return ResponseEntity.badRequest().body("Nama unit maksimal 90 karakter.");
        }
        String desc = (req.description() != null && !req.description().isBlank()) ? req.description().trim() : null;
        Integer id = req.unitId();
        if (id == null) {
            id = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(unit_id), 0) + 1 FROM unit", Integer.class);
        }
        boolean active = req.isActive() == null || req.isActive();
        Long nextSync = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sync_version), 0) + 1 FROM unit", Long.class);
        long syncVer = nextSync != null ? nextSync : 1L;

        try {
            jdbcTemplate.update("""
                    INSERT INTO unit (unit_id, unit_code, unit_name, description, is_active, updated_at, sync_version)
                    VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?)
                    ON CONFLICT (unit_id) DO UPDATE
                    SET unit_code    = EXCLUDED.unit_code,
                        unit_name    = EXCLUDED.unit_name,
                        description  = EXCLUDED.description,
                        is_active    = EXCLUDED.is_active,
                        updated_at   = CURRENT_TIMESTAMP,
                        sync_version = EXCLUDED.sync_version
                    """, id, code, name, desc, active, syncVer);
            return ResponseEntity.ok(new UnitDto(id, code, name, desc, active, syncVer, 0L, 0L, 0L));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Kode unit sudah digunakan.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        try {
            int deleted = jdbcTemplate.update("DELETE FROM unit WHERE unit_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unit tidak ditemukan");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Unit tidak dapat dihapus karena masih direferensikan oleh Brand, Cabang (Site), atau Promo.");
        }
    }

    public record UnitDto(
            Integer unitId,
            String unitCode,
            String unitName,
            String description,
            boolean isActive,
            Long syncVersion,
            long totalBrands,
            long totalSites,
            long totalUsers
    ) {}

    public record UnitRequest(
            Integer unitId,
            String unitCode,
            String unitName,
            String description,
            Boolean isActive
    ) {}
}
