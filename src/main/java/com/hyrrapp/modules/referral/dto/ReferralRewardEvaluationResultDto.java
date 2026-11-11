package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.EligibilityEvaluationOutcome;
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
public class ReferralRewardEvaluationResultDto {
    private Long evaluationId;
    private Long referralId;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private Long ruleId;
    private Integer ruleVersion;
    private RewardMilestone evaluatedMilestone;
    private EligibilityEvaluationOutcome outcome;
    private BigDecimal evaluatedAmount;
    private String currency;
    private String reasonCode;
    private String reasonMessage;
    private String idempotencyKey;
    private String evidenceJson;
    private LocalDateTime evaluatedAt;
}

