package com.hyrrapp.modules.referral.hiring.dto;

import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardMilestone;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HiringRewardEligibilityDto {
    private Long id;
    private Long referralSubmissionId;
    private Long jobApplicationId;
    private Long candidateUserId;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private Long bountyRuleId;
    private Integer ruleVersion;
    private HiringRewardMilestone qualifyingMilestone;
    private HiringRewardEligibilityStatus status;
    private BigDecimal rewardAmount;
    private String currency;
    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType;
    private BigDecimal creditRewardQuantity;
    private String creditAwardReference;
    private String creditLifecycleState;
    private String decisionReason;
    private Long hiringVerificationId;
    private Long joiningConfirmationId;
    private String sourceEventId;
    private String idempotencyKey;
    private String correlationId;
    private String reviewNotes;
    private Long reviewedByUserId;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

