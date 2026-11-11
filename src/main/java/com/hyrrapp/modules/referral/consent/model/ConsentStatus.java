package com.hyrrapp.modules.referral.consent.model;

/**
 * Controlled lifecycle states for candidate consent records.
 */
public enum ConsentStatus {
    REQUESTED,
    GRANTED,
    DECLINED,
    WITHDRAWN,
    EXPIRED,
    SUPERSEDED;

    public boolean isActive() {
        return this == GRANTED;
    }
}

