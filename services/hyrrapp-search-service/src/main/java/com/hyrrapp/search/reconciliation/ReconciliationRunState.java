package com.hyrrapp.search.reconciliation;

/**
 * Lifecycle state of a search reconciliation run.
 */
public enum ReconciliationRunState {
    NOT_STARTED,
    RUNNING,
    COMPLETED,
    COMPLETED_WITH_ERRORS,
    FAILED,
    CANCELLED
}

