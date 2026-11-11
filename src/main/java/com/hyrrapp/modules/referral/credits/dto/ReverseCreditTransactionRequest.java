package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditReversalReasonType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

/**
 * Request payload to reverse an eligible historical credit transaction through a linked compensating ledger entry.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReverseCreditTransactionRequest {

    @NotBlank(message = "originalTransactionReference is required")
    private String originalTransactionReference;

    /**
     * Optional partial reversal amount. If null, reverses the entire original credit quantity.
     */
    @DecimalMin(value = "0.01", message = "reversalAmount must be greater than zero")
    private BigDecimal reversalAmount;

    @NotNull(message = "reversalReasonType is required")
    private CreditReversalReasonType reversalReasonType;

    @NotBlank(message = "reversalReasonNotes is required")
    private String reversalReasonNotes;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

