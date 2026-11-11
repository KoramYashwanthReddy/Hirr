package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralRewardEvaluationRequest {

    @NotNull(message = "Referral ID is required")
    private Long referralId;

    private Long campaignId;

    private Long jobId;

    @NotNull(message = "Milestone is required")
    private RewardMilestone milestone;

    private LocalDateTime eventTimestamp;

    private String evidenceJson;

    private String idempotencyKey;

    private String evaluationNotes;
}

