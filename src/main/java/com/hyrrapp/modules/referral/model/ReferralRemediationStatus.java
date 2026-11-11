package com.hyrrapp.modules.referral.model;

/**
 * Remediation lifecycle state for quarantined referral records.
 */
public enum ReferralRemediationStatus {
    UNRESOLVED,
    REMEDIATED,
    FALSE_POSITIVE,
    PERMANENTLY_QUARANTINED
}

