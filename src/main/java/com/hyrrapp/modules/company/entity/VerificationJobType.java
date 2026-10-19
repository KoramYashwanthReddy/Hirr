package com.hyrrapp.modules.company.entity;

/**
 * Standard enterprise job types for Company Verification background processing (Module 26).
 */
public enum VerificationJobType {
    STATUS_SYNCHRONIZATION,
    SLA_DEADLINE_EVALUATION,
    BULK_ACTION_EXECUTION,
    NOTIFICATION_DISPATCH_RETRY,
    DRIFT_RECONCILIATION,
    REPORT_EXPORT,
    DATA_RETENTION_CLEANUP
}
