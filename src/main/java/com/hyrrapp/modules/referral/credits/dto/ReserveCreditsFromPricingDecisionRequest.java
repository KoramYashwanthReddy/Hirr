package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReserveCreditsFromPricingDecisionRequest {

    @NotBlank(message = "decisionReference is required")
    private String decisionReference;

    private String walletReference;
    private Long accountPositionId;

    @NotBlank(message = "businessOperationType is required")
    private String businessOperationType;

    private String businessOperationReference;
    private String reservationNotes;

    /**
     * Optional client-asserted credit amount; if provided, must match the authoritative
     * server-calculated totalCreditRequirement on the pricing decision or be rejected as tampering.
     */
    private BigDecimal clientAssertedCreditAmount;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

