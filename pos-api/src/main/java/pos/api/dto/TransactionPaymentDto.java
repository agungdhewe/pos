package pos.api.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record TransactionPaymentDto(
        @NotNull Long txPaymentId,
        @NotNull Integer paymentmethodId,
        Integer deviceId,
        @NotNull BigDecimal amount,
        String referenceNo,
        @NotNull OffsetDateTime paidAt
) {
}
