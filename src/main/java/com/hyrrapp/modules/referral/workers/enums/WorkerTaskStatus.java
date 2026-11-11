package com.hyrrapp.modules.referral.workers.enums;

/**
 * Lifecycle execution states for coordinated background worker tasks (Module 93).
 */
public enum WorkerTaskStatus {
    /**
     * Eligible for pickup and execution by any available worker instance.
     */
    READY,

    /**
     * Actively claimed by a worker instance under an unexpired lease.
     */
    CLAIMED,

    /**
     * Completed successfully; terminal or ready for subsequent scheduled cycle.
     */
    SUCCEEDED,

    /**
     * Failed with a transient error; awaiting scheduled backoff retry.
     */
    RETRY_WAIT,

    /**
     * Terminal poison state; maximum retries exhausted or non-retryable business failure.
     */
    DEAD_LETTER,

    /**
     * Manually or programmatically suspended by emergency control.
     */
    SUSPENDED
}

