package com.hyrrapp.common.saga;

/**
 * Execution status for an individual step within a Saga (Module 17).
 */
public enum SagaStepStatus {
    /** Step is scheduled and eligible for execution. */
    PENDING,

    /** Step is actively executing its local transaction. */
    RUNNING,

    /** Step committed its local transaction successfully. */
    SUCCEEDED,

    /** Step encountered an error during execution. */
    FAILED,

    /** Step is currently running its compensating action. */
    COMPENSATING,

    /** Step successfully executed its compensating transaction. */
    COMPENSATED,

    /** Step compensation encountered an unrecoverable failure. */
    COMPENSATION_FAILED,

    /** Step was skipped due to workflow branching or prior failure. */
    SKIPPED
}
