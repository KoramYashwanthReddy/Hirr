package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

/**
 * Request payload for atomic direct credit consumption (immediate deduction of available credits).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DirectCreditConsumptionRequest {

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
    private String reason;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;

    private String correlationId;
}

