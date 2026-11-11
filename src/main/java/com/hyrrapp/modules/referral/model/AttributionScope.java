package com.hyrrapp.modules.referral.model;

/**
 * Defines the boundary within which first-touch referral attribution is established and locked.
 * - JOB_SPECIFIC: Scoped to a candidate and a specific job posting. Multiple distinct jobs can have distinct referrers.
 * - CAMPAIGN: Scoped to a candidate across the entire campaign within a tenant company.
 */
public enum AttributionScope {
    JOB_SPECIFIC,
    CAMPAIGN
}

