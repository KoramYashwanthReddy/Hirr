package com.hyrrapp.modules.referral.distribution.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalculateDistributionRequest {

    @NotNull(message = "Referral ID is required")
    private Long referralId;

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    @NotBlank(message = "Reward obligation reference is required")
    private String rewardObligationReference;

    private Long sourceCalculationId;

    @NotNull(message = "Gross bounty amount is required")
    @DecimalMin(value = "0.01", message = "Gross bounty amount must be positive")
    private BigDecimal grossBountyAmount;

    private String currency;
    private String idempotencyKey;
}

