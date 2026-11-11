package com.hyrrapp.modules.referral.hiring.dto;

import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardMilestone;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HiringDecisionExplanationDto {
    private Long eligibilityId;
    private Long referralSubmissionId;
    private Long jobApplicationId;
    private HiringRewardMilestone milestone;
    private HiringRewardEligibilityStatus status;
    private BigDecimal rewardAmount;
    private String currency;
    private String summary;
    private List<ExplanationChecklistItem> checklist;
}

