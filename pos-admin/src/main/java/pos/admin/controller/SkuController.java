package pos.admin.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.entity.SkuBarcodeEntity;
import pos.admin.entity.SkuEntity;
import pos.admin.repository.SkuBarcodeRepository;
import pos.admin.repository.SkuRepository;

@RestController
@RequestMapping("/api/admin/skus")
public class SkuController {

    private static final String SELECT_SKU_COLS = """
            SELECT
                s.sku_id,
                s.sku_isdisabled,
                s.sku_code,
                s.sku_name,
                s.product_code,
                s.variance_code,
                s.skuopt_code,
                s.brand_id,
                b.brand_code,
                b.brand_name,
                b.unit_id,
                u.unit_code,
                u.unit_name,
                s.is_consignment,
                s.partner_id,
                p.partner_name,
                s.origro,
                s.orictg,
                s.gro_id,
                s.ctg_id,
                s.sea_id,
                s.sellprice,
                s.disctype,
                s.discvalue,
                s.is_taxable,
                s.sync_version
            """;

    private static final String FROM_SKU_BASE = """
            FROM sku s
            LEFT JOIN brand b ON b.brand_id = s.brand_id
            LEFT JOIN unit u ON u.unit_id = b.unit_id
            LEFT JOIN partner p ON p.partner_id = s.partner_id
            WHERE 1=1
            """;

    private final SkuRepository skuRepository;
    private final SkuBarcodeRepository skuBarcodeRepository;
    private final JdbcTemplate jdbcTemplate;

    public SkuController(
            SkuRepository skuRepository,
            SkuBarcodeRepository skuBarcodeRepository,
            JdbcTemplate jdbcTemplate
    ) {
        this.skuRepository = skuRepository;
        this.skuBarcodeRepository = skuBarcodeRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public SkuPageDto findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer unitId,
            @RequestParam(required = false) Integer brandId,
            @RequestParam(required = false) Boolean isConsignment,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        int safeSize = Math.clamp(size, 1, 200);
        int requestedPage = Math.max(page, 0);

        StringBuilder fromWhere = new StringBuilder(FROM_SKU_BASE);
        List<Object> filterParams = new ArrayList<>();
        if (unitId != null) {
            fromWhere.append(" AND b.unit_id = ?");
            filterParams.add(unitId);
        }
        if (brandId != null) {
            fromWhere.append(" AND s.brand_id = ?");
            filterParams.add(brandId);
        }
        if (isConsignment != null) {
            fromWhere.append(" AND s.is_consignment = ?");
            filterParams.add(isConsignment);
        }
        if (partnerId != null) {
            fromWhere.append(" AND s.partner_id = ?");
            filterParams.add(partnerId);
        }
        UserSkuScope scope = resolveUserSkuScope();
        if (scope.partnerId() != null) {
            fromWhere.append(" AND s.partner_id = ?");
            filterParams.add(scope.partnerId());
        }
        if (scope.allowedUnitIds() != null && !scope.allowedUnitIds().isEmpty()) {
            fromWhere.append(" AND b.unit_id IN (");
            for (int i = 0; i < scope.allowedUnitIds().size(); i++) {
                if (i > 0) fromWhere.append(", ");
                fromWhere.append("?");
                filterParams.add(scope.allowedUnitIds().get(i));
            }
            fromWhere.append(")");
        }
        if (q != null && !q.isBlank()) {
            String kw = "%" + q.trim() + "%";
            fromWhere.append("""
                     AND (
                        LOWER(COALESCE(s.sku_code, '')) LIKE LOWER(?)
                        OR LOWER(COALESCE(s.sku_name, '')) LIKE LOWER(?)
                        OR LOWER(COALESCE(s.product_code, '')) LIKE LOWER(?)
                        OR EXISTS (
                            SELECT 1 FROM sku_barcode sb
                            WHERE sb.sku_id = s.sku_id AND LOWER(sb.barcode) LIKE LOWER(?)
                        )
                    )
                    """);
            filterParams.add(kw);
            filterParams.add(kw);
            filterParams.add(kw);
            filterParams.add(kw);
        }

        Long countResult = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) " + fromWhere,
                Long.class,
                filterParams.toArray()
        );
        long totalElements = countResult != null ? countResult : 0L;
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int safePage = (totalPages > 0 && requestedPage >= totalPages) ? (totalPages - 1) : requestedPage;
        long offset = (long) safePage * safeSize;

        List<Object> queryParams = new ArrayList<>(filterParams);
        queryParams.add(safeSize);
        queryParams.add(offset);

        String dataSql = SELECT_SKU_COLS + fromWhere + " ORDER BY s.sku_id ASC LIMIT ? OFFSET ?";
        List<SkuRowDto> rows = jdbcTemplate.query(dataSql, (rs, rowNum) -> new SkuRowDto(
                rs.getLong("sku_id"),
                rs.getBoolean("sku_isdisabled"),
                rs.getString("sku_code"),
                rs.getString("sku_name"),
                rs.getString("product_code"),
                rs.getString("variance_code"),
                rs.getString("skuopt_code"),
                rs.getObject("brand_id") != null ? rs.getInt("brand_id") : null,
                rs.getString("brand_code"),
                rs.getString("brand_name"),
                rs.getObject("unit_id") != null ? rs.getInt("unit_id") : null,
                rs.getString("unit_code"),
                rs.getString("unit_name"),
                rs.getBoolean("is_consignment"),
                rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                rs.getString("partner_name"),
                rs.getString("origro"),
                rs.getString("orictg"),
                rs.getObject("gro_id") != null ? rs.getInt("gro_id") : null,
                rs.getObject("ctg_id") != null ? rs.getInt("ctg_id") : null,
                rs.getObject("sea_id") != null ? rs.getShort("sea_id") : null,
                rs.getBigDecimal("sellprice"),
                rs.getString("disctype"),
                rs.getBigDecimal("discvalue"),
                rs.getBoolean("is_taxable"),
                rs.getLong("sync_version")
        ), queryParams.toArray());

        return new SkuPageDto(rows, safePage, safeSize, totalElements, totalPages);
    }

    private record UserSkuScope(Integer partnerId, List<Integer> allowedUnitIds) {}

    private UserSkuScope resolveUserSkuScope() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null || auth.getName().isBlank()) {
            return new UserSkuScope(null, List.of());
        }
        List<Integer> partnerRows = jdbcTemplate.query(
                "SELECT partner_id FROM \"user\" WHERE LOWER(username) = LOWER(?)",
                (rs, rowNum) -> rs.getObject("partner_id") != null ? rs.getInt("partner_id") : null,
                auth.getName()
        );
        Integer partnerId = partnerRows.isEmpty() ? null : partnerRows.getFirst();
        List<Integer> unitIds = jdbcTemplate.query(
                """
                SELECT uu.unit_id
                FROM user_unit uu
                JOIN "user" u ON u.user_id = uu.user_id
                WHERE LOWER(u.username) = LOWER(?)
                ORDER BY uu.unit_id ASC
                """,
                (rs, rowNum) -> rs.getInt("unit_id"),
                auth.getName()
        );
        return new UserSkuScope(partnerId, unitIds);
    }

    @GetMapping("/brands")
    public List<Integer> findBrands() {
        return skuRepository.findDistinctBrandIds();
    }

    @GetMapping("/{id}/barcodes")
    public List<SkuBarcodeEntity> findBarcodes(@PathVariable Long id) {
        return skuBarcodeRepository.findBySkuIdOrderByIsPrimaryDescBarcodeIdAsc(Objects.requireNonNull(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    public ResponseEntity<?> save(@RequestBody SkuEntity sku) {
        Objects.requireNonNull(sku);
        if (sku.getSkuCode() == null || sku.getSkuCode().isBlank()
                || sku.getSkuName() == null || sku.getSkuName().isBlank()) {
            return ResponseEntity.badRequest().body("Kode SKU dan nama SKU wajib diisi.");
        }
        if (sku.getBrandId() == null) {
            return ResponseEntity.badRequest().body("Brand wajib dipilih untuk setiap SKU.");
        }

        boolean consignment = Boolean.TRUE.equals(sku.getIsConsignment());
        if (consignment && sku.getPartnerId() == null) {
            return ResponseEntity.badRequest().body("Partner wajib dipilih apabila SKU berstatus Consignment.");
        }
        if (!consignment && sku.getPartnerId() != null) {
            return ResponseEntity.badRequest().body("Partner tidak boleh diisi apabila SKU bukan Consignment.");
        }
        sku.setIsConsignment(consignment);

        String disctype = sku.getDisctype() != null ? sku.getDisctype().trim().toUpperCase() : "NONE";
        if (!List.of("NONE", "VALUE", "RATE").contains(disctype)) {
            return ResponseEntity.badRequest().body("Tipe diskon harus NONE, VALUE, atau RATE.");
        }
        BigDecimal discvalue = "NONE".equals(disctype)
                ? BigDecimal.ZERO
                : (sku.getDiscvalue() != null ? sku.getDiscvalue() : BigDecimal.ZERO);
        if (discvalue.compareTo(BigDecimal.ZERO) < 0) {
            return ResponseEntity.badRequest().body("Nilai diskon tidak boleh negatif.");
        }
        if ("RATE".equals(disctype) && discvalue.compareTo(BigDecimal.valueOf(100)) > 0) {
            return ResponseEntity.badRequest().body("Diskon persentase (RATE) tidak boleh melebihi 100%.");
        }

        if (sku.getSkuId() == null) {
            Long nextId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(sku_id), 1000) + 1 FROM sku", Long.class);
            sku.setSkuId(nextId != null ? nextId : 1001L);
        }
        sku.setSkuCode(sku.getSkuCode().trim());
        sku.setSkuName(sku.getSkuName().trim());
        sku.setProductCode(sku.getProductCode() != null ? sku.getProductCode().trim() : "");
        sku.setVarianceCode(sku.getVarianceCode() != null ? sku.getVarianceCode().trim() : "");
        sku.setSkuoptCode(sku.getSkuoptCode() != null ? sku.getSkuoptCode().trim() : "");
        sku.setSellprice(sku.getSellprice() != null ? sku.getSellprice() : BigDecimal.ZERO);
        sku.setDisctype(disctype);
        sku.setDiscvalue(discvalue);
        if (sku.getSkuIsdisabled() == null) sku.setSkuIsdisabled(false);
        if (sku.getIsTaxable() == null) sku.setIsTaxable(true);
        sku.setUpdatedAt(LocalDateTime.now());

        Long nextSync = jdbcTemplate.queryForObject("SELECT GREATEST(nextval('sku_sync_version_seq'), COALESCE((SELECT MAX(sync_version) + 1 FROM sku), 1))", Long.class);
        sku.setSyncVersion(nextSync != null ? nextSync : 1L);

        try {
            SkuEntity saved = skuRepository.save(sku);
            skuRepository.flush();
            return ResponseEntity.ok(saved);
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Kode SKU sudah terdaftar pada Brand ini atau referensi Brand/Partner tidak valid.");
        }
    }

    @PostMapping("/{id}/barcodes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public ResponseEntity<?> addBarcode(@PathVariable Long id, @RequestBody BarcodeRequest req) {
        SkuEntity sku = skuRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SKU tidak ditemukan"));
        UserSkuScope scope = resolveUserSkuScope();
        if (scope.partnerId() != null && !Objects.equals(scope.partnerId(), sku.getPartnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke SKU ini");
        }
        if (req.barcode() == null || req.barcode().isBlank()) {
            return ResponseEntity.badRequest().body("Barcode wajib diisi.");
        }
        boolean isPrimary = Boolean.TRUE.equals(req.isPrimary());
        boolean isActive = req.isActive() == null || Boolean.TRUE.equals(req.isActive());
        if (isPrimary) {
            jdbcTemplate.update("UPDATE sku_barcode SET is_primary = FALSE WHERE sku_id = ?", id);
        }
        Long nextBarcodeId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(barcode_id), 0) + 1 FROM sku_barcode", Long.class);
        long barcodeId = nextBarcodeId != null ? nextBarcodeId : 1L;
        Long nextSync = jdbcTemplate.queryForObject("SELECT GREATEST(nextval('sku_sync_version_seq'), COALESCE((SELECT MAX(sync_version) + 1 FROM sku_barcode), 1))", Long.class);
        long syncVer = nextSync != null ? nextSync : 1L;

        try {
            jdbcTemplate.update("""
                    INSERT INTO sku_barcode (barcode_id, sku_id, brand_id, barcode, is_primary, sync_version, is_active)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, barcodeId, id, sku.getBrandId(), req.barcode().trim(), isPrimary, syncVer, isActive);
            return ResponseEntity.status(HttpStatus.CREATED).build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Barcode sudah terdaftar pada Brand yang sama.");
        }
    }

    @PutMapping("/{id}/barcodes/{barcodeId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public ResponseEntity<?> updateBarcode(
            @PathVariable Long id,
            @PathVariable Long barcodeId,
            @RequestBody BarcodeRequest req
    ) {
        SkuEntity sku = skuRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SKU tidak ditemukan"));
        UserSkuScope scope = resolveUserSkuScope();
        if (scope.partnerId() != null && !Objects.equals(scope.partnerId(), sku.getPartnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke SKU ini");
        }
        if (req.barcode() == null || req.barcode().isBlank()) {
            return ResponseEntity.badRequest().body("Barcode wajib diisi.");
        }
        boolean isPrimary = Boolean.TRUE.equals(req.isPrimary());
        boolean isActive = req.isActive() == null || Boolean.TRUE.equals(req.isActive());
        if (isPrimary) {
            jdbcTemplate.update("UPDATE sku_barcode SET is_primary = FALSE WHERE sku_id = ? AND barcode_id <> ?", id, barcodeId);
        }
        Long nextSync = jdbcTemplate.queryForObject("SELECT GREATEST(nextval('sku_sync_version_seq'), COALESCE((SELECT MAX(sync_version) + 1 FROM sku_barcode), 1))", Long.class);
        long syncVer = nextSync != null ? nextSync : 1L;

        try {
            int updated = jdbcTemplate.update("""
                    UPDATE sku_barcode
                    SET barcode = ?, brand_id = ?, is_primary = ?, is_active = ?, sync_version = ?
                    WHERE sku_id = ? AND barcode_id = ?
                    """, req.barcode().trim(), sku.getBrandId(), isPrimary, isActive, syncVer, id, barcodeId);
            if (updated == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Barcode tidak ditemukan");
            }
            return ResponseEntity.ok().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("Barcode sudah terdaftar pada Brand yang sama.");
        }
    }

    @DeleteMapping("/{id}/barcodes/{barcodeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    public void deleteBarcode(@PathVariable Long id, @PathVariable Long barcodeId) {
        SkuEntity sku = skuRepository.findById(Objects.requireNonNull(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SKU tidak ditemukan"));
        UserSkuScope scope = resolveUserSkuScope();
        if (scope.partnerId() != null && !Objects.equals(scope.partnerId(), sku.getPartnerId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Anda tidak memiliki akses ke SKU ini");
        }
        int deleted = jdbcTemplate.update("DELETE FROM sku_barcode WHERE sku_id = ? AND barcode_id = ?", id, barcodeId);
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Barcode tidak ditemukan");
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PARTNER')")
    @Transactional
    public ResponseEntity<String> delete(@PathVariable Long id) {
        Long txRef = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sales_tx_item WHERE sku_id = ?", Long.class, id);
        if (txRef != null && txRef > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("SKU sudah pernah ditransaksikan dan tidak dapat dihapus. Silakan ubah status SKU menjadi Disabled (Nonaktif).");
        }
        try {
            jdbcTemplate.update("DELETE FROM sku_barcode WHERE sku_id = ?", id);
            jdbcTemplate.update("DELETE FROM sku_branch_price WHERE sku_id = ?", id);
            skuRepository.deleteById(Objects.requireNonNull(id));
            skuRepository.flush();
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("SKU tidak dapat dihapus karena masih direferensikan oleh data lain.");
        }
    }

    public record SkuRowDto(
            Long skuId,
            boolean skuIsdisabled,
            String skuCode,
            String skuName,
            String productCode,
            String varianceCode,
            String skuoptCode,
            Integer brandId,
            String brandCode,
            String brandName,
            Integer unitId,
            String unitCode,
            String unitName,
            boolean isConsignment,
            Integer partnerId,
            String partnerName,
            String origro,
            String orictg,
            Integer groId,
            Integer ctgId,
            Short seaId,
            BigDecimal sellprice,
            String disctype,
            BigDecimal discvalue,
            boolean isTaxable,
            Long syncVersion
    ) {}

    public record SkuPageDto(
            List<SkuRowDto> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record BarcodeRequest(String barcode, Boolean isPrimary, Boolean isActive) {}
}
