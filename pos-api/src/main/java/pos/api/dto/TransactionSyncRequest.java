package pos.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record TransactionSyncRequest(
        @NotNull Long txId,
        @NotBlank String txNumber,
        @NotNull Integer siteId,
        @NotNull Integer channelId,
        Long siteeventId,
        @NotNull Integer terminalId,
        @NotNull Long shiftId,
        @NotNull Long cashierId,
        Long salespersonId,
        Long customerId,
        @NotNull Integer txstatusId,
        Long refTxId,
        @NotNull OffsetDateTime txDate,
        @NotNull BigDecimal grossAmount,
        @NotNull BigDecimal discountAmount,
        @NotNull BigDecimal taxAmount,
        @NotNull BigDecimal netAmount,
        String voidReason,
        Long approvedBy,
        @NotBlank String posVersion,
        @NotEmpty @Valid List<TransactionItemDto> items,
        @NotEmpty @Valid List<TransactionPaymentDto> payments
) {
}
