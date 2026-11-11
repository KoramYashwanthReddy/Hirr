package com.hyrrapp.modules.referral.outcome.dto;

import com.hyrrapp.modules.referral.outcome.model.OutcomeVerificationStatus;
import com.hyrrapp.modules.referral.outcome.model.ReferralPolicyImpact;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResolveEarlyTerminationRequest {

    @NotNull(message = "decision is required")
    private OutcomeVerificationStatus decision;

    private ReferralPolicyImpact policyImpact;

    @Size(max = 2000)
    private String reviewNotes;
}

