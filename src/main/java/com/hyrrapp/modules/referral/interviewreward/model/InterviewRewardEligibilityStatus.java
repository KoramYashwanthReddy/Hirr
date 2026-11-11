package com.hyrrapp.modules.referral.interviewreward.model;

/**
 * Status of conditional referral micro-reward eligibility derived from interview milestones (Module 33).
 */
public enum InterviewRewardEligibilityStatus {
    /**
     * Initial evaluation state before asynchronous checks finalize.
     */
    PENDING_VALIDATION,

    /**
     * Qualifying milestone and all prerequisite conditions verified. Micro-reward eligibility granted.
     * Note: This signifies eligibility; settlement/payout is managed downstream.
     */
    ELIGIBLE,

    /**
     * Conditions not met (e.g., milestone unconfigured, candidate disqualified, caps reached).
     */
    INELIGIBLE,

    /**
     * Potential fraud warning, missing attribution consensus, or rule-mandated manual review.
     */
    REQUIRES_REVIEW,

    /**
     * Previously granted eligibility cancelled or rescinded due to interview cancellation or policy invalidation.
     */
    REVOKED,

    /**
     * Overridden or replaced by an authoritative administrative correction or newer milestone.
     */
    SUPERSEDED
}

