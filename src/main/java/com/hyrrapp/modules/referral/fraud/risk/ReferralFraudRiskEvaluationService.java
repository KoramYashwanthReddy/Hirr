package com.hyrrapp.modules.referral.fraud.risk;

import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;

/**
 * Intelligent, Explainable Risk Evaluation Service for Referral Fraud Prevention (Module 100).
 *
 * Evaluates referral submissions and reward claims against deterministic risk rules:
 * - Anti-Self-Referral validation
 * - Circular Referral Rings (User A refers B, B refers A)
 * - Velocity Bursts (rapid referral submission rate)
 * - Reward Concentration (abnormal proportion of company rewards from single referrer)
 * - Candidate Attribution Conflicts
 * - Existing Fraud Case Records
 * - Unresolved Data Integrity Quarantines
 */
public interface ReferralFraudRiskEvaluationService {

    /**
     * Evaluates fraud risk for an existing referral submission entity.
     */
    ReferralRiskAssessmentResult evaluateReferralRisk(ReferralSubmissionEntity submission);

    /**
     * Evaluates fraud risk for a referral submission by ID.
     */
    ReferralRiskAssessmentResult evaluateReferralRisk(Long referralId);

    /**
     * Checks whether reward credit issuance is blocked by active fraud risk or open investigation.
     */
    boolean isIssuanceBlocked(Long referralId);
}

