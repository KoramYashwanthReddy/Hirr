package com.hyrrapp.modules.persistence.migration;

/**
 * Execution status for migration ledger entries (Module 48).
 */
public enum MigrationStatus {
    /**
     * Migration record created and awaiting initial execution.
     */
    PENDING,

    /**
     * Migration actively in progress.
     */
    RUNNING,

    /**
     * Resuming execution from last durable checkpoint.
     */
    RESUMING,

    /**
     * Migration successfully completed and verified by reconciliation.
     */
    COMPLETED,

    /**
     * Migration execution encountered an error and stopped.
     */
    FAILED,

    /**
     * Migration failed with data corruption or unrecoverable conflict; requires human operator review.
     */
    MANUAL_REVIEW_REQUIRED,

    /**
     * Migration was rolled back via compensating actions.
     */
    ROLLED_BACK
}
