package com.hyrrapp.modules.company.entity;

/**
 * Robust state lifecycle for durable Company Verification background jobs (Module 26).
 */
public enum VerificationJobStatus {
    QUEUED,
    PROCESSING,
    RETRY_WAIT,
    COMPLETED,
    FAILED,
    DEAD_LETTERED,
    CANCELLED
}
