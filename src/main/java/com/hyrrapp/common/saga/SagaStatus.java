package com.hyrrapp.common.saga;

/**
 * State machine coordinates for distributed Saga workflow execution (Module 17).
 */
public enum SagaStatus {
    /** Saga has been initialized and persisted, ready for first step dispatch. */
    PENDING,

    /** Saga is actively executing forward steps. */
    RUNNING,

    /** A step encountered an unrecoverable failure; compensating transactions are executing in reverse order. */
    COMPENSATING,

    /** All forward steps completed successfully. Terminal success state. */
    COMPLETED,

    /** All compensatable steps were successfully compensated. Terminal compensated state. */
    COMPENSATED,

    /** Forward step failed before any compensatable steps were executed, or terminal failure reached. */
    FAILED,

    /** A compensation action failed or an outcome is uncertain; requires operator review. */
    MANUAL_INTERVENTION_REQUIRED,

    /** Saga was cancelled by administrative policy prior to critical commitment. */
    CANCELLED
}
