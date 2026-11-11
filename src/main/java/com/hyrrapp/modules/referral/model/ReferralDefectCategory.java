package com.hyrrapp.modules.referral.model;

/**
 * Categories of data integrity defects audited and quarantined in Module 09.
 */
public enum ReferralDefectCategory {
    REFERENTIAL_INTEGRITY,
    BUSINESS_UNIQUENESS,
    REQUIRED_FIELD,
    DOMAIN_CONSISTENCY,
    TENANT_CONSISTENCY,
    TEMPORAL_SEQUENCE
}

