package com.hyrrapp.modules.persistence.migration;

/**
 * Categorization of migration failures to govern safe automated recovery vs operator review (Module 48).
 */
public enum MigrationFailureCategory {
    /**
     * No failure occurred.
     */
    NONE,

    /**
     * Transient network error, lock wait timeout, or temporary broker unavailability.
     * Safe for automatic retry from last checkpoint.
     */
    TRANSIENT_RETRYABLE,

    /**
     * Data integrity invariant violation, schema type mismatch, or orphaned entity.
     * Unsafe for automatic retry; requires human investigation and manual remediation.
     */
    DATA_CORRUPTION_MANUAL,

    /**
     * Unique key conflict or stale target state that requires compensating cleanup
     * before re-execution.
     */
    TARGET_CONFLICT_COMPENSATE,

    /**
     * Incompatible schema detected between application expectations and target database.
     * Execution strictly blocked.
     */
    SCHEMA_MISMATCH_BLOCKED
}
