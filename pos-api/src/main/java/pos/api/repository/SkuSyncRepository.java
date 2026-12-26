package pos.api.repository;

import pos.api.dto.SkuSyncItem;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SkuSyncRepository {

    private static final String DELTA_SYNC_SQL = """
            SELECT
                s.sku_id,
                s.sku_isdisabled,
                s.sku_code,
                s.sku_name,
                s.product_code,
                s.variance_code,
                s.skuopt_code,
                s.brand_id,
                s.is_consignment,
                s.partner_id,
                COALESCE(bp.sellprice, s.sellprice) AS sellprice,
                COALESCE(bp.disctype, s.disctype) AS disctype,
                COALESCE(bp.discvalue, s.discvalue) AS discvalue,
                s.is_taxable,
                GREATEST(s.sync_version, COALESCE(bp.sync_version, 0)) AS effective_sync_version
            FROM sku s
            LEFT JOIN sku_branch_price bp
                ON bp.sku_id = s.sku_id
                AND bp.site_id = ?
                AND CURRENT_TIMESTAMP BETWEEN bp.effective_from AND bp.effective_to
            WHERE GREATEST(s.sync_version, COALESCE(bp.sync_version, 0)) > ?
            ORDER BY effective_sync_version ASC, s.sku_id ASC
            LIMIT ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public SkuSyncRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<SkuSyncItem> findDeltaSkus(int siteId, long sinceVersion, int limitPlusOne) {
        return jdbcTemplate.query(
                DELTA_SYNC_SQL,
                (rs, rowNum) -> new SkuSyncItem(
                        rs.getLong("sku_id"),
                        rs.getBoolean("sku_isdisabled"),
                        rs.getString("sku_code"),
                        rs.getString("sku_name"),
                        rs.getString("product_code"),
                        rs.getString("variance_code"),
                        rs.getString("skuopt_code"),
                        rs.getObject("brand_id", Integer.class),
                        rs.getBoolean("is_consignment"),
                        rs.getObject("partner_id", Integer.class),
                        rs.getBigDecimal("sellprice"),
                        rs.getString("disctype"),
                        rs.getBigDecimal("discvalue"),
                        rs.getBoolean("is_taxable"),
                        rs.getLong("effective_sync_version")
                ),
                siteId,
                sinceVersion,
                limitPlusOne
        );
    }
}
