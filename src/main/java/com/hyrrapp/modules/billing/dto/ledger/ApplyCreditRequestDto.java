package com.hyrrapp.modules.billing.dto.ledger;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplyCreditRequestDto {

    private Long billingAccountId;

    @NotNull(message = "amountToApply is required")
    @DecimalMin(value = "0.01", message = "amountToApply must be greater than zero")
    private BigDecimal amountToApply;

    @Builder.Default
    private String currency = "INR";

    private String targetInvoiceNumber;

    private String targetCheckoutReference;

    private String idempotencyKey;

    private String businessReason;
}
