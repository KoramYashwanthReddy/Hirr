package com.hyrrapp.modules.jobs.enums;

/**
 * Authoritative verification and eligibility lifecycle states for Individual Job Posters.
 */
public enum PosterVerificationStatus {
    NOT_REQUESTED("Not Requested", false, true),
    PENDING_VERIFICATION("Pending Verification", false, true),
    PENDING_REVIEW("Pending Review", false, true),
    VERIFIED("Verified", true, true),
    REJECTED("Rejected", false, true),
    SUSPENDED("Suspended", false, false),
    REVOKED("Revoked", false, false),
    EXPIRED("Expired", false, true);

    private final String displayName;
    private final boolean canPublish;
    private final boolean canDraft;

    PosterVerificationStatus(String displayName, boolean canPublish, boolean canDraft) {
        this.displayName = displayName;
        this.canPublish = canPublish;
        this.canDraft = canDraft;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean canPublish() {
        return canPublish;
    }

    public boolean canDraft() {
        return canDraft;
    }
}
