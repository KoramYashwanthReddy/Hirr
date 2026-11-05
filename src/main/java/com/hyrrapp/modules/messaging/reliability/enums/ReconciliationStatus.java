package com.hyrrapp.modules.messaging.reliability.enums;

/**
 * Execution status of an event reconciliation run (Module 36).
 */
public enum ReconciliationStatus {
    STARTED,
    IN_PROGRESS,
    COMPLETED,
    COMPLETED_WITH_INCONSISTENCIES,
    FAILED,
    CANCELLED
}

