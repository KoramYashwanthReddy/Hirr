package com.hyrrapp.modules.referral.lifecycle.model;

/**
 * Unique identifiers for recognized referral lifecycle transitions.
 */
public enum ReferralTransitionId {
    TR_SUBMIT,
    TR_REQUEST_CANDIDATE_ACTION,
    TR_CANDIDATE_ACCEPT,
    TR_EVALUATE_ELIGIBILITY,
    TR_MARK_ELIGIBLE,
    TR_LINK_APPLICATION,
    TR_START_RECRUITMENT,
    TR_COMPLETE,
    TR_DISQUALIFY,
    TR_FLAG_FOR_REVIEW,
    TR_CLEAR_REVIEW,
    TR_CANCEL,
    TR_EXPIRE,
    TR_ADMIN_OVERRIDE
}

