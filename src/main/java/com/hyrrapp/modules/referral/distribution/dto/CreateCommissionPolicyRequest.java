package com.hyrrapp.modules.referral.distribution.dto;

import com.hyrrapp.modules.referral.distribution.enums.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateCommissionPolicyRequest {

    @NotBlank(message = "Policy name is required")
    private String policyName;

    private String description;

    @NotNull(message = "Policy scope is required")
    private PolicyScope scope;

    private Long companyId;
    private Long campaignId;

    @NotNull(message = "Policy type is required")
    private PolicyType policyType;

    @NotNull(message = "Fee calculation type is required")
    private FeeCalculationType feeCalculationType;

    @DecimalMin(value = "0.0000", message = "Rate percentage must be non-negative")
    @DecimalMax(value = "100.0000", message = "Rate percentage cannot exceed 100%")
    private BigDecimal ratePercentage;

    @DecimalMin(value = "0.00", message = "Fixed amount must be non-negative")
    private BigDecimal fixedAmount;

    @DecimalMin(value = "0.00", message = "Minimum fee amount must be non-negative")
    private BigDecimal minFeeAmount;

    @DecimalMin(value = "0.00", message = "Maximum fee amount must be non-negative")
    private BigDecimal maxFeeAmount;

    private String calculationBase;

    @NotNull(message = "Fee bearing party is required")
    private FeeBearingParty feeBearingParty;

    private String currency;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
}

