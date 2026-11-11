package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditRewardPolicyDto {
    private Long id;
    private String policyReference;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private String policyCode;
    private String policyName;
    private Integer policyVersion;
    private RewardUnitType rewardUnitType;
    private CreditRewardStructureType rewardStructureType;
    private HirrCreditAccountType targetAccountType;
    private BigDecimal baseCreditQuantity;
    private BigDecimal interviewMicroCreditQuantity;
    private BigDecimal hiringCreditQuantity;
    private BigDecimal maxCreditCap;
    private RewardMilestone targetMilestone;
    private Integer retentionDays;
    private CreditExpirationPolicyType expirationPolicyType;
    private Integer expirationDays;
    private Boolean allowNegativeBalanceOnReversal;
    private CreditPolicyStatus status;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String conditionsJson;
    private String idempotencyKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

