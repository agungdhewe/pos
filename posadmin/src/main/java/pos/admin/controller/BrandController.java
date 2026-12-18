package pos.admin.controller;

import java.util.ArrayList;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/brands")
public class BrandController {

    private final JdbcTemplate jdbcTemplate;

    public BrandController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<BrandDto> findAll(@RequestParam(required = false) Integer unitId) {
        StringBuilder sql = new StringBuilder("""
                SELECT
                    b.brand_id,
                    b.brand_code,
                    b.brand_name,
                    b.unit_id,
                    u.unit_code,
                    u.unit_name,
                    b.is_active,
                    COUNT(s.sku_id) AS total_skus
                FROM brand b
                JOIN unit u ON u.unit_id = b.unit_id
                LEFT JOIN sku s ON s.brand_id = b.brand_id
                WHERE 1=1
                """);
        List<Object> params = new ArrayList<>();
        if (unitId != null) {
            sql.append(" AND b.unit_id = ?");
            params.add(unitId);
        }
        sql.append(" GROUP BY b.brand_id, b.brand_code, b.brand_name, b.unit_id, u.unit_code, u.unit_name, b.is_active ORDER BY b.brand_id ASC");

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new BrandDto(
                rs.getInt("brand_id"),
                rs.getString("brand_code"),
                rs.getString("brand_name"),
                rs.getInt("unit_id"),
                rs.getString("unit_code"),
                rs.getString("unit_name"),
                rs.getBoolean("is_active"),
                rs.getLong("total_skus")
        ), params.toArray());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> save(@RequestBody BrandRequest req) {
        if (req.brandCode() == null || req.brandCode().isBlank()
                || req.brandName() == null || req.brandName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode dan nama brand wajib diisi.");
        }
        if (req.unitId() == null) {
            return ResponseEntity.badRequest().body("Setiap brand wajib mereferensi ke 1 Unit.");
        }
        Integer id = req.brandId();
        if (id == null) {
            id = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(brand_id), 100) + 1 FROM brand", Integer.class);
        }
        boolean active = req.isActive() == null || req.isActive();
        try {
            jdbcTemplate.update("""
                    INSERT INTO brand (brand_id, brand_code, brand_name, unit_id, is_active)
                    VALUES (?, ?, ?, ?, ?)
                    ON CONFLICT (brand_id) DO UPDATE
                    SET brand_code = EXCLUDED.brand_code,
                        brand_name = EXCLUDED.brand_name,
                        unit_id    = EXCLUDED.unit_id,
                        is_active  = EXCLUDED.is_active
                    """,
                    id, req.brandCode().trim(), req.brandName().trim(), req.unitId(), active
            );
            return ResponseEntity.ok(new BrandDto(id, req.brandCode().trim(), req.brandName().trim(), req.unitId(), null, null, active, 0L));
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Kode brand sudah digunakan atau Unit tidak valid.");
        }
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public BrandDto update(@PathVariable Integer id, @RequestBody BrandRequest req) {
        if (req.unitId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unit wajib dipilih");
        }
        boolean active = req.isActive() == null || req.isActive();
        int updated = jdbcTemplate.update(
                "UPDATE brand SET brand_code = ?, brand_name = ?, unit_id = ?, is_active = ? WHERE brand_id = ?",
                req.brandCode(), req.brandName(), req.unitId(), active, id
        );
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand not found");
        }
        return new BrandDto(id, req.brandCode(), req.brandName(), req.unitId(), null, null, active, 0L);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<String> delete(@PathVariable Integer id) {
        Long skuCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sku WHERE brand_id = ?", Long.class, id);
        if (skuCount != null && skuCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Brand tidak dapat dihapus karena masih digunakan oleh " + skuCount + " SKU.");
        }
        try {
            int deleted = jdbcTemplate.update("DELETE FROM brand WHERE brand_id = ?", id);
            if (deleted == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand not found");
            }
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Brand tidak dapat dihapus karena masih direferensikan oleh Promo.");
        }
    }

    public record BrandDto(
            Integer brandId,
            String brandCode,
            String brandName,
            Integer unitId,
            String unitCode,
            String unitName,
            boolean isActive,
            long totalSkus
    ) {}

    public record BrandRequest(Integer brandId, String brandCode, String brandName, Integer unitId, Boolean isActive) {}
}
