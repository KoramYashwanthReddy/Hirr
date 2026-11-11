package com.hyrrapp.modules.referral.distribution.dto;

import com.hyrrapp.modules.referral.distribution.enums.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommissionPolicyDto {

    private Long id;
    private String policyCode;
    private String policyName;
    private String description;
    private PolicyScope scope;
    private Long companyId;
    private Long campaignId;
    private PolicyType policyType;
    private FeeCalculationType feeCalculationType;
    private BigDecimal ratePercentage;
    private BigDecimal fixedAmount;
    private BigDecimal minFeeAmount;
    private BigDecimal maxFeeAmount;
    private String calculationBase;
    private FeeBearingParty feeBearingParty;
    private String currency;
    private CommissionPolicyStatus status;
    private Integer currentVersionNumber;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Long createdByUserId;
    private Long activatedByUserId;
    private LocalDateTime retiredAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

