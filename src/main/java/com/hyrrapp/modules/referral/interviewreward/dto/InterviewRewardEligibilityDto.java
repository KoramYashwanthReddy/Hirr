package com.hyrrapp.modules.referral.interviewreward.dto;

import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardEligibilityStatus;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardMilestone;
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
public class InterviewRewardEligibilityDto {
    private Long id;
    private Long referralSubmissionId;
    private Long jobApplicationId;
    private Long interviewId;
    private Long candidateUserId;
    private Long companyId;
    private Long campaignId;
    private Long jobId;
    private InterviewRewardMilestone qualifyingMilestone;
    private InterviewRewardEligibilityStatus status;
    private String decisionReason;
    private Long ruleId;
    private Integer ruleVersion;
    private BigDecimal rewardAmount;
    private String currency;
    private com.hyrrapp.modules.referral.credits.enums.RewardUnitType rewardUnitType;
    private BigDecimal creditRewardQuantity;
    private String creditAwardReference;
    private String creditLifecycleState;
    private String sourceEventId;
    private String correlationId;
    private String reviewNotes;
    private Long reviewedByUserId;
    private LocalDateTime reviewedAt;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

