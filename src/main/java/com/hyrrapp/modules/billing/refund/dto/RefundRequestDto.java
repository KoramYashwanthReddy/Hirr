package com.hyrrapp.modules.billing.refund.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
    @Size(max = 500, message = "Refund reason must not exceed 500 characters")
    @Pattern(regexp = ".*\\S.*", message = "Refund reason must contain non-whitespace characters")
    private String reason;

    @Size(max = 128, message = "Idempotency key must not exceed 128 characters")
    @Pattern(regexp = "^[A-Za-z0-9._:-]*$", message = "Idempotency key contains unsupported characters")
    private String idempotencyKey;

    @Builder.Default
    private String cancellationPolicy = "CANCEL_IMMEDIATELY";

    private String adminNotes;
}
