package com.hyrrapp.modules.referral.distribution.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistributionPreviewRequest {

    @NotNull(message = "Gross bounty amount is required")
    @DecimalMin(value = "0.01", message = "Gross bounty amount must be positive")
    private BigDecimal grossBountyAmount;

    private Long calculationId;
    private Long commissionPolicyId;
    private Long serviceFeePolicyId;
    private String currency;
}

