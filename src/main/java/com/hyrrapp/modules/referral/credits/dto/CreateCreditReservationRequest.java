package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Request payload to create a temporary hold (reservation) of available Hirr Credits.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCreditReservationRequest {

    private String walletReference;
    private Long accountPositionId;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than zero")
    private BigDecimal amount;

    @NotNull(message = "featureType is required")
    private RedeemableFeatureType featureType;

    @NotBlank(message = "businessOperationType is required")
    private String businessOperationType;

    private String businessOperationReference;
    private String reservationNotes;
    private String pricingDecisionReference;
    private String pricingPolicyCode;
    private Integer pricingPolicyVersion;

    /**
     * Optional Time-To-Live in minutes. Defaults to 15 minutes if not provided.
     */
    private Integer ttlMinutes;

    private LocalDateTime explicitExpirationTimestamp;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

