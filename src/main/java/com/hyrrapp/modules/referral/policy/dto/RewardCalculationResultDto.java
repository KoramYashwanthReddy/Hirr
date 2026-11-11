package com.hyrrapp.modules.referral.policy.dto;

import com.hyrrapp.modules.referral.policy.enums.CalculationOutcome;
import com.hyrrapp.modules.referral.policy.enums.RewardMilestone;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardCalculationResultDto {

    private String calculationReference;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private Long referralId;
    private Long applicationId;
    private Long candidateId;
    private Long policyId;
    private Long policyVersionId;
    private Integer policyVersionNumber;
    private RewardMilestone qualifyingMilestone;
    private String qualifyingTierCode;
    private BigDecimal calculatedRewardAmount;
    private String currency;
    private CalculationOutcome eligibilityOutcome;
    private String calculationReason;
    private String rewardObligationReference;
    private String reservationReference;
    private Boolean isReserved;
    private String idempotencyKey;
    private LocalDateTime calculatedAt;
}

