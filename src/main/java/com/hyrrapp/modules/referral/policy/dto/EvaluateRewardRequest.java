package com.hyrrapp.modules.referral.policy.dto;

import com.hyrrapp.modules.referral.policy.enums.RewardMilestone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvaluateRewardRequest {

    private Long policyId;

    @NotNull(message = "Referral ID is required")
    private Long referralId;

    @NotNull(message = "Application ID is required")
    private Long applicationId;

    private Long candidateId;
    private Long jobId;

    @NotNull(message = "Qualifying milestone is required")
    private RewardMilestone qualifyingMilestone;

    @Builder.Default
    private List<RewardMilestone> completedMilestones = new ArrayList<>();

    @NotBlank(message = "Reward obligation reference is required")
    private String rewardObligationReference;

    private String idempotencyKey;
}

