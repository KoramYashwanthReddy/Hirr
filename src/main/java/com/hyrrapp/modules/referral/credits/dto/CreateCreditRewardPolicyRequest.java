package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditExpirationPolicyType;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardStructureType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class CreateCreditRewardPolicyRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    private Long campaignId;
    private Long jobId;

    @NotBlank(message = "Policy code is required")
    private String policyCode;

    @NotBlank(message = "Policy name is required")
    private String policyName;

    private CreditRewardStructureType rewardStructureType;
    private HirrCreditAccountType targetAccountType;

    @NotNull(message = "Base credit quantity is required")
    private BigDecimal baseCreditQuantity;

    private BigDecimal interviewMicroCreditQuantity;
    private BigDecimal hiringCreditQuantity;
    private BigDecimal maxCreditCap;
    private RewardMilestone targetMilestone;
    private Integer retentionDays;
    private CreditExpirationPolicyType expirationPolicyType;
    private Integer expirationDays;
    private Boolean allowNegativeBalanceOnReversal;
    private Boolean activateImmediately;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private String conditionsJson;
    private String idempotencyKey;
}

