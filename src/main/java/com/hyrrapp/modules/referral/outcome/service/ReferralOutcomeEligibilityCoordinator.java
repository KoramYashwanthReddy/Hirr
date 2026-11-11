package com.hyrrapp.modules.referral.outcome.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.outcome.entity.ReferralEarlyTerminationEntity;
import com.hyrrapp.modules.referral.outcome.entity.ReferralRecruitmentOutcomeEntity;
import com.hyrrapp.modules.referral.outcome.model.ReferralPolicyImpact;

/**
 * Coordinates the policy-driven downstream referral impact of negative or terminating recruitment outcomes (Module 35).
 */
public interface ReferralOutcomeEligibilityCoordinator {

    /**
     * Coordinates referral lifecycle and reward eligibility impacts resulting from a recorded outcome.
     */
    ReferralPolicyImpact coordinateOutcomeImpact(ReferralRecruitmentOutcomeEntity outcome, UserPrincipal principal);

    /**
     * Coordinates reward impact resulting from early employment termination.
     */
    ReferralPolicyImpact coordinateEarlyTerminationImpact(ReferralEarlyTerminationEntity termination, UserPrincipal principal);
}

