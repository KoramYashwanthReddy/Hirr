package com.hyrrapp.notification.entity;

/**
 * Module 24: Lifecycle status states for durable scheduled background jobs.
 */
public enum ScheduledJobStatus {
    /**
     * Job is scheduled and waiting for scheduled_time to arrive.
     */
    SCHEDULED,

    /**
     * Job has been atomically claimed by a worker with an active lease.
     */
    RUNNING,

    /**
     * Job successfully finished and side-effects executed.
     */
    COMPLETED,

    /**
     * Job was cancelled explicitly by user, system, or superseded business event.
     */
    CANCELLED,

    /**
     * Job failed permanently or exceeded maximum retries.
     */
    FAILED,

    /**
     * Job encountered transient failure; waiting for next_attempt_time with exponential backoff.
     */
    RETRY_WAIT,

    /**
     * Job became permanently ineligible due to recipient suppression, consent revocation, or deleted event.
     */
    EXPIRED,

    /**
     * Stale job was recovered after worker crash/lease expiry and re-queued.
     */
    STALE_RECOVERED
}

