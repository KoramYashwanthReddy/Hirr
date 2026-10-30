package com.hyrrapp.modules.recruitment.consistency.enums;

/**
 * Outcome status of a distributed reconciliation sweep or evaluation (Module 31).
 */
public enum ReconciliationStatus {
    /** Target downstream state perfectly matches authoritative entity state */
    CONSISTENT,

    /** Discrepancy identified between authoritative and downstream state */
    DISCREPANCY_DETECTED,

    /** Discrepancy was successfully resolved via automated forward-recovery */
    RECONCILED,

    /** Automated recovery attempt encountered an error */
    FAILED,

    /** Inconsistency cannot be automatically recovered; requires human authorization */
    MANUAL_INTERVENTION_REQUIRED
}

