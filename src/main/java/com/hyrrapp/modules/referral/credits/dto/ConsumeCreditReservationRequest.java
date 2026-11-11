package com.hyrrapp.modules.referral.credits.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.math.BigDecimal;

/**
 * Request payload to consume an active credit reservation upon successful completion of business operation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsumeCreditReservationRequest {

    @NotBlank(message = "reservationReference is required")
    private String reservationReference;

    /**
     * Optional amount to consume. If null, the entire unconsumed reserved amount is consumed.
     */
    @DecimalMin(value = "0.01", message = "consumptionAmount must be greater than zero")
    private BigDecimal consumptionAmount;

    private String businessOperationReference;
    private String consumptionNotes;

    /**
     * If true, any remaining reserved credit not consumed by this request will be immediately released to AVAILABLE balance.
     */
    @Builder.Default
    private Boolean releaseRemainingUnconsumed = true;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

