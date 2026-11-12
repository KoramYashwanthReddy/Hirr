package com.hyrrapp.modules.jobs.trust;

/**
 * Standardized, stable reason codes for Module 15 Trust Consistency and Provenance Reconciliation.
 */
public final class TrustReasonCode {

    private TrustReasonCode() {}

    // Consistency states
    public static final String CONSISTENT_EVIDENCE = "CONSISTENT_EVIDENCE";
    public static final String LIMITED_EVIDENCE = "LIMITED_EVIDENCE";
    public static final String CONFLICTING_EVIDENCE = "CONFLICTING_EVIDENCE";
    public static final String UNABLE_TO_EVALUATE = "UNABLE_TO_EVALUATE";

    // Company Trust
    public static final String COMPANY_VERIFIED_BY_AUTHORITY = "COMPANY_VERIFIED_BY_AUTHORITY";
    public static final String COMPANY_UNVERIFIED = "COMPANY_UNVERIFIED";
    public static final String COMPANY_NOT_ASSOCIATED = "COMPANY_NOT_ASSOCIATED";
    public static final String COMPANY_STATUS_MISMATCH = "COMPANY_STATUS_MISMATCH";

    // Recruiter / Publisher Trust
    public static final String PUBLISHER_AUTHORIZED = "PUBLISHER_AUTHORIZED";
    public static final String PUBLISHER_MEMBERSHIP_REVOKED = "PUBLISHER_MEMBERSHIP_REVOKED";
    public static final String PUBLISHER_UNVERIFIED = "PUBLISHER_UNVERIFIED";
    public static final String PUBLISHER_NOT_FOUND = "PUBLISHER_NOT_FOUND";
    public static final String PUBLISHING_AUTHORIZATION_MISMATCH = "PUBLISHING_AUTHORIZATION_MISMATCH";

    // Job Lifecycle & Availability
    public static final String JOB_LIFECYCLE_ACTIVE = "JOB_LIFECYCLE_ACTIVE";
    public static final String JOB_LIFECYCLE_MISMATCH = "JOB_LIFECYCLE_MISMATCH";
    public static final String REVOKED_OR_CLOSED_EXPOSED = "REVOKED_OR_CLOSED_EXPOSED";
    public static final String JOB_EXPIRED = "JOB_EXPIRED";
    public static final String JOB_UNAPPROVED = "JOB_UNAPPROVED";

    // Freshness & Completeness
    public static final String FRESHNESS_EVIDENCE_CONFIRMED = "FRESHNESS_EVIDENCE_CONFIRMED";
    public static final String FRESHNESS_CLAIM_UNSUPPORTED = "FRESHNESS_CLAIM_UNSUPPORTED";
    public static final String COMPLETENESS_CONFIRMED = "COMPLETENESS_CONFIRMED";
    public static final String COMPLETENESS_CLAIM_MISMATCH = "COMPLETENESS_CLAIM_MISMATCH";

    // Provenance & Dependencies
    public static final String PROVENANCE_VERIFIED = "PROVENANCE_VERIFIED";
    public static final String PROVENANCE_UNAVAILABLE = "PROVENANCE_UNAVAILABLE";
    public static final String DEPENDENCY_UNAVAILABLE = "DEPENDENCY_UNAVAILABLE";
}

