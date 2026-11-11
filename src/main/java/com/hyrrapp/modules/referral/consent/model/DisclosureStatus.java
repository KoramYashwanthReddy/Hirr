package com.hyrrapp.modules.referral.consent.model;

/**
 * Status lifecycle for candidate referral disclosure presentation and acknowledgment.
 */
public enum DisclosureStatus {
    REQUIRED,
    PRESENTED,
    ACKNOWLEDGED,
    SUPERSEDED,
    INVALIDATED;

    public boolean isAcknowledged() {
        return this == ACKNOWLEDGED;
    }
}

