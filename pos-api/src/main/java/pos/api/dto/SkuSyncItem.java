package pos.api.dto;

import java.math.BigDecimal;

public record SkuSyncItem(
        Long skuId,
        Boolean skuIsdisabled,
        String skuCode,
        String skuName,
        String productCode,
        String varianceCode,
        String skuoptCode,
        Integer brandId,
        Boolean isConsignment,
        Integer partnerId,
        BigDecimal sellprice,
        String disctype,
        BigDecimal discvalue,
        Boolean isTaxable,
        Long syncVersion
) {
}
