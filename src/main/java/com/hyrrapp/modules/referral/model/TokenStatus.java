package com.hyrrapp.modules.referral.model;

/**
 * Lifecycle states for referral tokens and links (Module 13 & 14).
 * ACTIVE: Link is currently active and eligible for referral submissions (if not expired).
 * INACTIVE: Link is temporarily paused/inactive.
 * EXPIRED: Link has passed its expiration boundary (persisted or runtime-evaluated).
 * REVOKED: Link was explicitly revoked by an authorized actor; terminal and irreversible.
 */
public enum TokenStatus {
    ACTIVE,
    INACTIVE,
    EXPIRED,
    REVOKED;

    public boolean isTerminal() {
        return this == REVOKED;
    }

    public boolean canAcceptReferral() {
        return this == ACTIVE;
    }
}
