package com.hyrrapp.modules.billing.refund.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
public class RefundRequestDto {
    @NotNull(message = "Transaction ID is required")
    private Long transactionId;

    private Long billingAccountId;

    @NotNull(message = "Refund amount is required")
    @DecimalMin(value = "0.01", message = "Refund amount must be strictly greater than zero")
    private BigDecimal amount;

    private String currency;

    @NotBlank(message = "Refund reason is required")
    private String reason;

    private String idempotencyKey;

    @Builder.Default
    private String cancellationPolicy = "CANCEL_IMMEDIATELY";

    private String adminNotes;
}
