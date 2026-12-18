package pos.admin.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pos.admin.entity.SiteEntity;
import pos.admin.repository.SiteRepository;

@RestController
@RequestMapping("/api/admin/sites")
public class SiteController {

    private final SiteRepository siteRepository;
    private final JdbcTemplate jdbcTemplate;

    public SiteController(SiteRepository siteRepository, JdbcTemplate jdbcTemplate) {
        this.siteRepository = siteRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<SiteRowDto> findAll(@RequestParam(required = false) Integer unitId) {
        StringBuilder sql = new StringBuilder("""
                SELECT
                    s.site_id,
                    s.site_code,
                    s.site_name,
                    s.unit_id,
                    u.unit_code,
                    u.unit_name,
                    s.is_active
                FROM site s
                JOIN unit u ON u.unit_id = s.unit_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (unitId != null) {
            sql.append(" AND s.unit_id = ?");
            params.add(unitId);
        }
        sql.append(" ORDER BY s.site_id ASC");

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new SiteRowDto(
                rs.getInt("site_id"),
                rs.getString("site_code"),
                rs.getString("site_name"),
                rs.getInt("unit_id"),
                rs.getString("unit_code"),
                rs.getString("unit_name"),
                rs.getBoolean("is_active")
        ), params.toArray());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> save(@RequestBody SiteEntity site) {
        Objects.requireNonNull(site);
        if (site.getSiteCode() == null || site.getSiteCode().isBlank()
                || site.getSiteName() == null || site.getSiteName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode dan nama cabang wajib diisi.");
        }
        if (site.getUnitId() == null) {
            return ResponseEntity.badRequest().body("Cabang (Site) wajib memiliki Unit.");
        }
        if (site.getSiteId() == null) {
            Integer nextId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(site_id), 0) + 1 FROM site", Integer.class);
            site.setSiteId(nextId != null ? nextId : 1);
        }
        if (site.getIsActive() == null) {
            site.setIsActive(true);
        }
        try {
            SiteEntity saved = siteRepository.save(site);
            siteRepository.flush();
            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Kode cabang sudah digunakan atau Unit tidak valid.");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        try {
            siteRepository.deleteById(Objects.requireNonNull(id));
            siteRepository.flush();
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Cabang tidak dapat dihapus karena masih direferensikan oleh Terminal atau Transaksi.");
        }
    }

    public record SiteRowDto(
            Integer siteId,
            String siteCode,
            String siteName,
            Integer unitId,
            String unitCode,
            String unitName,
            boolean isActive
    ) {}
}
