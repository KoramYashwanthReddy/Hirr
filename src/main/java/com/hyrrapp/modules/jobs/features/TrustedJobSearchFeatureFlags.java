package com.hyrrapp.modules.jobs.features;

/**
 * Authoritative, uniquely identifiable feature flag keys for Trusted Job Search.
 * Governs release boundaries across discovery, matching, verification, and transparency.
 */
public final class TrustedJobSearchFeatureFlags {

    private TrustedJobSearchFeatureFlags() {}

    /**
     * Master flag controlling employer trust verification credentials, verification badges,
     * and authoritative verification evidence presentation.
     */
    public static final String FLAG_VERIFICATION_BADGE = "TRUSTED_JOB_SEARCH_VERIFICATION_BADGE";

    /**
     * Governs deterministic candidate-job compatibility scoring, match tier explainability,
     * and missing skills gap disclosure.
     */
    public static final String FLAG_EXPLAINABLE_MATCH = "EXPLAINABLE_MATCH_SCORING";

    /**
     * Controls employer response commitments, response deadlines, and candidate application
     * timeline transparency tracking.
     */
    public static final String FLAG_RESPONSE_COMMITMENTS = "APPLICATION_RESPONSE_COMMITMENTS";

    /**
     * Controls multi-facet advanced salary, workplace flexibility, and applicant volume filtering.
     * When disabled, basic keyword and location job search remains fully operational (fail-open).
     */
    public static final String FLAG_ENHANCED_FILTERS = "ENHANCED_JOB_SEARCH_FILTERS";
}

