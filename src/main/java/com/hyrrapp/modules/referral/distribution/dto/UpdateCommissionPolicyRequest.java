package com.hyrrapp.modules.referral.distribution.dto;

import com.hyrrapp.modules.referral.distribution.enums.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateCommissionPolicyRequest {

    private String policyName;
    private String description;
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
    private FeeBearingParty feeBearingParty;
    private String currency;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
}

