package com.hyrrapp.modules.billing.security.protection;

/**
 * Validation readiness status of an inspected system or integration secret.
 */
public enum SecretValidationStatus {
    /**
     * Secret is configured, meets entropy/length requirements, and passed validation.
     */
    VALID,

    /**
     * Secret value is present but failed format, algorithm, or length validation.
     */
    INVALID,

    /**
     * Required secret is not configured.
     */
    MISSING_REQUIRED,

    /**
     * Secret matches a known predictable default (e.g. 'secret', 'changeme', 'password123').
     */
    WEAK_DEFAULT_REJECTED,

    /**
     * Secret is valid but scheduled for rotation or rotation is in progress.
     */
    ROTATION_PENDING
}
