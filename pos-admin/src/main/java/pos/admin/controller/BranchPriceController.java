package pos.admin.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pos.admin.dto.PageResponse;

@RestController
@RequestMapping({"/api/admin/site-prices", "/api/admin/branch-prices"})
public class BranchPriceController {

    private static final String LIST_SQL = """
            SELECT
                bp.site_id,
                st.site_code,
                bp.sku_id,
                sk.sku_code,
                sk.sku_name,
                bp.sellprice,
                bp.disctype,
                bp.discvalue,
                bp.effective_from,
                bp.effective_to,
                bp.sync_version
            FROM sku_branch_price bp
            JOIN site st ON st.site_id = bp.site_id
            JOIN sku sk ON sk.sku_id = bp.sku_id
            WHERE 1=1
            """;

    private final JdbcTemplate jdbcTemplate;

    public BranchPriceController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public List<BranchPriceDto> findAll(
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Long skuId
    ) {
        List<Object> params = new ArrayList<>();
        String filterSql = buildFilterSql(siteId, skuId, params);
        return queryBranchPrices(
                LIST_SQL + filterSql + " ORDER BY bp.site_id ASC, bp.sku_id ASC, bp.effective_from DESC",
                params.toArray()
        );
    }

    @GetMapping(params = "page")
    public PageResponse<BranchPriceDto> findPaged(
            @RequestParam(required = false) Integer siteId,
            @RequestParam(required = false) Long skuId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        int safeSize = PageResponse.clampSize(size);
        List<Object> filterParams = new ArrayList<>();
        String filterSql = buildFilterSql(siteId, skuId, filterParams);

        Long countRes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sku_branch_price bp JOIN site st ON st.site_id = bp.site_id JOIN sku sk ON sk.sku_id = bp.sku_id WHERE 1=1" + filterSql,
                Long.class,
                filterParams.toArray()
        );
        long totalElements = countRes != null ? countRes : 0L;
        int totalPages = PageResponse.calcTotalPages(totalElements, safeSize);
        int safePage = PageResponse.clampPage(page, totalPages);
        long offset = (long) safePage * safeSize;

        List<Object> dataParams = new ArrayList<>(filterParams);
        dataParams.add(safeSize);
        dataParams.add(offset);

        List<BranchPriceDto> rows = queryBranchPrices(
                LIST_SQL + filterSql + " ORDER BY bp.site_id ASC, bp.sku_id ASC, bp.effective_from DESC LIMIT ? OFFSET ?",
                dataParams.toArray()
        );
        return new PageResponse<>(rows, safePage, safeSize, totalElements, totalPages);
    }

    private String buildFilterSql(Integer siteId, Long skuId, List<Object> params) {
        StringBuilder sql = new StringBuilder();
        if (siteId != null) {
            sql.append(" AND bp.site_id = ?");
            params.add(siteId);
        }
        if (skuId != null) {
            sql.append(" AND bp.sku_id = ?");
            params.add(skuId);
        }
        return sql.toString();
    }

    private List<BranchPriceDto> queryBranchPrices(String sql, Object[] args) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> new BranchPriceDto(
                rs.getInt("site_id"),
                rs.getString("site_code"),
                rs.getLong("sku_id"),
                rs.getString("sku_code"),
                rs.getString("sku_name"),
                rs.getBigDecimal("sellprice"),
                rs.getString("disctype"),
                rs.getBigDecimal("discvalue"),
                rs.getTimestamp("effective_from").toLocalDateTime(),
                rs.getTimestamp("effective_to") != null ? rs.getTimestamp("effective_to").toLocalDateTime() : null,
                rs.getLong("sync_version")
        ), args);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public void create(@RequestBody BranchPriceRequest req) {
        LocalDateTime from = req.effectiveFrom() != null ? req.effectiveFrom() : LocalDateTime.now().withNano(0);
        jdbcTemplate.update("""
                INSERT INTO sku_branch_price (
                    site_id, sku_id, sellprice, disctype, discvalue, effective_from, effective_to, sync_version
                ) VALUES (?, ?, ?, ?, ?, ?, ?, nextval('sku_sync_version_seq'))
                """,
                req.siteId(),
                req.skuId(),
                req.sellprice(),
                req.disctype() != null ? req.disctype() : "NONE",
                req.discvalue() != null ? req.discvalue() : BigDecimal.ZERO,
                Timestamp.valueOf(from),
                req.effectiveTo() != null ? Timestamp.valueOf(req.effectiveTo()) : null
        );
    }

    @PutMapping("/{siteId}/{skuId}")
    @PreAuthorize("hasRole('ADMIN')")
    public void update(
            @PathVariable Integer siteId,
            @PathVariable Long skuId,
            @RequestParam LocalDateTime effectiveFrom,
            @RequestBody BranchPriceRequest req
    ) {
        int updated = jdbcTemplate.update("""
                UPDATE sku_branch_price
                SET sellprice = ?, disctype = ?, discvalue = ?, effective_to = ?, sync_version = nextval('sku_sync_version_seq')
                WHERE site_id = ? AND sku_id = ? AND effective_from = ?
                """,
                req.sellprice(),
                req.disctype() != null ? req.disctype() : "NONE",
                req.discvalue() != null ? req.discvalue() : BigDecimal.ZERO,
                req.effectiveTo() != null ? Timestamp.valueOf(req.effectiveTo()) : null,
                siteId,
                skuId,
                Timestamp.valueOf(effectiveFrom)
        );
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch price not found");
        }
    }

    @DeleteMapping("/{siteId}/{skuId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(
            @PathVariable Integer siteId,
            @PathVariable Long skuId,
            @RequestParam LocalDateTime effectiveFrom
    ) {
        int deleted = jdbcTemplate.update(
                "DELETE FROM sku_branch_price WHERE site_id = ? AND sku_id = ? AND effective_from = ?",
                siteId, skuId, Timestamp.valueOf(effectiveFrom)
        );
        if (deleted == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch price not found");
        }
    }

    public record BranchPriceDto(
            Integer siteId,
            String siteCode,
            Long skuId,
            String skuCode,
            String skuName,
            BigDecimal sellprice,
            String disctype,
            BigDecimal discvalue,
            LocalDateTime effectiveFrom,
            LocalDateTime effectiveTo,
            Long syncVersion
    ) {}

    public record BranchPriceRequest(
            Integer siteId,
            Long skuId,
            BigDecimal sellprice,
            String disctype,
            BigDecimal discvalue,
            LocalDateTime effectiveFrom,
            LocalDateTime effectiveTo
    ) {}
}
