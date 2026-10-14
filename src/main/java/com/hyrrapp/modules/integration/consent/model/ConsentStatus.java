package com.hyrrapp.modules.integration.consent.model;

/**
 * Valid lifecycle states for an Integration Consent record.
 */
public enum ConsentStatus {
    /** Awaiting review and approval by an authorized tenant owner or administrator. */
    PENDING,

    /** Explicitly approved and currently authorized within tenant policy. */
    APPROVED,

    /** Explicitly rejected by an authorized reviewer. */
    REJECTED,

    /** Validity duration has passed; consent is no longer active. */
    EXPIRED,

    /** Explicitly revoked by user, administrator, or security action. */
    REVOKED
}
