package com.hyrrapp.modules.support.audit.entity;

public enum AuditExecutionStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    COMPLETED_WITH_FINDINGS,
    FAILED,
    CANCELLED
}

