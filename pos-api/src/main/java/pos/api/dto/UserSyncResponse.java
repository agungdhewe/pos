package pos.api.dto;

import java.util.List;

public record UserSyncResponse(
        List<UserSyncItem> items,
        Long maxVersion,
        Boolean hasMore
) {
}
