package pos.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record TransactionItemDto(
        @NotNull Long txItemId,
        @NotNull Long skuId,
        @NotBlank String skuCode,
        @NotBlank String skuName,
        Integer partnerId,
        @NotNull BigDecimal qty,
        @NotNull BigDecimal orisellprice,
        @NotBlank String oridisctype,
        @NotNull BigDecimal oridiscvalue,
        @NotNull BigDecimal sellprice,
        @NotBlank String disctype,
        @NotNull BigDecimal discvalue,
        Long promoId,
        @NotNull BigDecimal promoDiscount,
        @NotNull Boolean isTaxable,
        @NotNull BigDecimal taxAmount,
        @NotNull BigDecimal subtotal
) {
}
