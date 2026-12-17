package pos.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record ShiftSyncRequest(
        @NotNull Long shiftId,
        @NotNull Integer siteId,
        @NotNull Integer terminalId,
        @NotNull Long cashierId,
        @NotNull OffsetDateTime openedAt,
        OffsetDateTime closedAt,
        @NotNull BigDecimal openingCash,
        BigDecimal closingCash,
        @NotBlank String shiftStatus
) {
}
