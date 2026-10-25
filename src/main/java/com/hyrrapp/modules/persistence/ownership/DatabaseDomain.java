package com.hyrrapp.modules.persistence.ownership;

import lombok.Getter;

/**
 * Canonical database domain boundaries for HirrApp (Module 13).
 * Defines authoritative bounded contexts for data ownership and target schema separation.
 */
@Getter
public enum DatabaseDomain {
    IAM("iam", "Identity and Access Management", "Authoritative owner of users, credentials, and authentication sessions"),
    COMPANY_TENANT("company", "Company & Tenant Management", "Authoritative owner of companies, memberships, and tenant settings"),
    JOB_MANAGEMENT("jobs", "Job Management", "Authoritative owner of job postings, categories, and dynamic forms"),
    CANDIDATE_PROFILE("candidate", "Candidate Profile & Resume", "Authoritative owner of user profiles, resumes, and career goals"),
    APPLICATION_PIPELINE("application", "Job Application Lifecycle", "Authoritative owner of job applications and recruitment pipelines"),
    INTERVIEW_CALENDAR("interview", "Interview & Scheduling", "Authoritative owner of interview records and calendar synchronization"),
    RECOMMENDATION("recommendation", "Recommendation & Matching", "Authoritative owner of candidate-job matching and scoring"),
    BILLING_ENTITLEMENT("billing", "Billing & Subscriptions", "Authoritative owner of plans, invoices, and entitlement usage"),
    GOVERNANCE_AUDIT("governance", "Platform Governance & Audit", "Authoritative owner of audit logs, security events, and platform settings"),
    ANALYTICS_METERING("analytics", "Analytics & Usage Metering", "Authoritative owner of telemetry, feature analytics, and snapshots");

    private final String targetSchema;
    private final String displayName;
    private final String description;

    DatabaseDomain(String targetSchema, String displayName, String description) {
        this.targetSchema = targetSchema;
        this.displayName = displayName;
        this.description = description;
    }
}
