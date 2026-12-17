package pos.api.dto;

public record UserSyncItem(
        Long userId,
        String username,
        String fullName,
        Integer roleId,
        String pinHash,
        Boolean isActive,
        Long syncVersion
) {
}
