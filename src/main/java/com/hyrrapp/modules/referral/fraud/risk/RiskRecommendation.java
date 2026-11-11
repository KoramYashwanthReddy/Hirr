package com.hyrrapp.modules.referral.fraud.risk;

/**
 * Recommended enforcement action resulting from referral fraud risk evaluation (Module 100).
 */
public enum RiskRecommendation {
    /**
     * Low risk: Normal referral lifecycle and reward issuance can proceed automatically.
     */
    APPROVE,

    /**
     * Medium risk: Elevated signals require company admin or operational review before credit issuance.
     */
    FLAG_FOR_REVIEW,

    /**
     * High risk: Suspicious pattern detected; credit reward is held and automated investigation case created.
     */
    HOLD_FOR_INVESTIGATION,

    /**
     * Critical risk: Confirmed violation (e.g. self-referral, circular ring); reward claim is permanently rejected.
     */
    REJECT_DISQUALIFIED
}

