package com.hyrrapp.modules.billing.security.protection;

/**
 * Enterprise Data Classification tiers for HirrApp secrets and sensitive data.
 */
public enum DataClassification {
    /**
     * Public information intended for open distribution (e.g., plan slugs, currency codes, docs).
     */
    PUBLIC,

    /**
     * Non-public internal operational information (e.g., internal system IDs, metrics).
     */
    INTERNAL,

    /**
     * Sensitive business data requiring authorization (e.g., invoices, corporate billing accounts).
     */
    CONFIDENTIAL,

    /**
     * Personally Identifiable Information (PII) requiring strict privacy controls.
     */
    SENSITIVE_PERSONAL,

    /**
     * Credentials verifying identity (e.g., passwords, access tokens, API keys, OAuth secrets).
     */
    AUTHENTICATION_CREDENTIAL,

    /**
     * Cryptographic keys used for signing, HMAC, or encryption (e.g., JWT secret, AES master key).
     */
    CRYPTOGRAPHIC_SECRET,

    /**
     * Payment-related financial credentials (e.g., PANs, CVVs, bank account tokens, webhook secrets).
     */
    FINANCIALLY_SENSITIVE
}
