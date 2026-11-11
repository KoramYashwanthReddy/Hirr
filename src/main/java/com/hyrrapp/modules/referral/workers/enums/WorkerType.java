package com.hyrrapp.modules.referral.workers.enums;

/**
 * Categorization of coordinated referral and credit background worker jobs (Module 93).
 */
public enum WorkerType {
    /**
     * Periodic sweep for pending credit awards reaching retention maturity.
     */
    CREDIT_MATURATION_SWEEP,

    /**
     * Periodic sweep for liquid available credit awards reaching their expiration timestamp.
     */
    CREDIT_EXPIRATION_SWEEP,

    /**
     * Periodic sweep for expired temporary credit holds and checkout reservations.
     */
    RESERVATION_EXPIRATION_SWEEP,

    /**
     * Hourly batch evaluation for overdue pending referral payables.
     */
    REWARD_MATURATION_BATCH,

    /**
     * Granular per-award credit maturation item task.
     */
    CREDIT_AWARD_ITEM,

    /**
     * Granular per-reservation expiration or release item task.
     */
    RESERVATION_ITEM,

    /**
     * Periodic sweep for referral records and evidence documents reaching retention limits.
     */
    PRIVACY_RETENTION_SWEEP,

    /**
     * Generic distributed lifecycle background task.
     */
    GENERIC_LIFECYCLE_TASK
}

