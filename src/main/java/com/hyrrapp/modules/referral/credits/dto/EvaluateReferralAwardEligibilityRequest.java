package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateReferralAwardEligibilityRequest {

    @NotNull(message = "referralSubmissionId is required")
    private Long referralSubmissionId;

    @NotNull(message = "qualifyingMilestone is required")
    private RewardMilestone qualifyingMilestone;

    private String sourceEligibilityType;
    private Long sourceEligibilityId;
    private String sourceEventId;
    private String policyReference;
    private Boolean bypassApproval;
    private String evaluationNotes;
    private LocalDateTime evaluationTimestamp;
}

