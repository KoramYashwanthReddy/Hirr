package com.hyrrapp.modules.referral.interviewreward.dto;

import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardEligibilityStatus;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardMilestone;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewRewardDecisionExplanationDto {
    private Long eligibilityId;
    private Long referralSubmissionId;
    private Long interviewId;
    private InterviewRewardMilestone milestone;
    private InterviewRewardEligibilityStatus status;
    private BigDecimal rewardAmount;
    private String currency;
    private Long ruleId;
    private Integer ruleVersion;
    private String decisionReason;
    private List<ExplanationChecklistItem> checklist;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExplanationChecklistItem {
        private String checkName;
        private boolean passed;
        private String details;
    }
}

