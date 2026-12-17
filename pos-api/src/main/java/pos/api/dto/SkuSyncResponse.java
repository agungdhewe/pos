package pos.api.dto;

import java.util.List;

public record SkuSyncResponse(
        List<SkuSyncItem> items,
        Long maxVersion,
        Boolean hasMore
) {
}
