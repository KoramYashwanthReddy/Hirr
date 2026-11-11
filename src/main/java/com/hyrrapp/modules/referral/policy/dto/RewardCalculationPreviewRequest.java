package com.hyrrapp.modules.referral.policy.dto;

import com.hyrrapp.modules.referral.policy.enums.RewardMilestone;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardCalculationPreviewRequest {

    private Long policyId;
    private Integer policyVersionNumber;

    @NotNull(message = "Qualifying milestone is required")
    private RewardMilestone qualifyingMilestone;

    @Builder.Default
    private List<RewardMilestone> completedMilestones = new ArrayList<>();

    private Long referralId;
    private Long applicationId;
    private Long candidateId;
}

