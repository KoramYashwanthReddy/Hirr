package com.hyrrapp.modules.integration.model;

/**
 * Verification state for architecture components and roadmap modules.
 */
public enum ReadinessStatus {
    VERIFIED("Verified by real automated tests and active runtime validation"),
    PARTIALLY_IMPLEMENTED("Partially implemented; requires remediation or hardening"),
    NOT_IMPLEMENTED("Planned on roadmap but not yet implemented"),
    NOT_VERIFIED("Code exists but runtime test verification is missing or incomplete"),
    NOT_APPLICABLE("Not applicable to current deployment scope or environment"),
    BLOCKED("Blocked by upstream architectural prerequisites");

    private final String description;

    ReadinessStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
