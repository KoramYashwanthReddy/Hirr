package com.hyrrapp.modules.referral.outcome.dto;

import com.hyrrapp.modules.referral.outcome.model.OutcomeCategory;
import com.hyrrapp.modules.referral.outcome.model.ReferralPolicyImpact;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralOutcomePolicyExplanationDto {
    private Long outcomeId;
    private Long jobApplicationId;
    private Long referralSubmissionId;
    private OutcomeCategory outcomeCategory;
    private ReferralPolicyImpact policyImpact;
    private String rationale;
    private List<OutcomeImpactChecklistItem> checklist;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OutcomeImpactChecklistItem {
        private String policyRule;
        private boolean evaluated;
        private String resultDetails;
    }
}

