package com.hyrrapp.common.event.catalog;

/**
 * Enterprise Data Sensitivity Classification for Event Payloads (Module 22).
 */
public enum DataSensitivity {
    /** Safe for public discovery or general syndication */
    PUBLIC,

    /** Internal service communication; non-PII operational and analytical data */
    INTERNAL,

    /** Commercial or organizational confidentiality (e.g. pricing, subscription limits, hiring pipelines) */
    CONFIDENTIAL,

    /** Confidential Candidate/User PII (email, name, candidate profile pointers) */
    CONFIDENTIAL_PII,

    /** Personally Identifiable Information (candidate resume answers, email, phone); requires strict redaction */
    RESTRICTED_PII,

    /** Telemetry or aggregated metrics stripped of direct or quasi identifiers */
    ANONYMIZED
}
