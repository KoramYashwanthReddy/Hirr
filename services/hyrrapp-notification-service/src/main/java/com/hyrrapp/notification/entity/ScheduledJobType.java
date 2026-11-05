package com.hyrrapp.notification.entity;

/**
 * Module 24: Canonical background job and reminder types.
 */
public enum ScheduledJobType {
    /**
     * Reminder for an upcoming candidate/interviewer interview.
     */
    INTERVIEW_REMINDER,

    /**
     * Follow-up reminder for pending candidate actions (document upload, offer review).
     */
    CANDIDATE_ACTION_REMINDER,

    /**
     * Periodic batch aggregation and email dispatch for user digests.
     */
    DIGEST_DISPATCH,

    /**
     * Release of non-essential notifications held during recipient quiet hours.
     */
    QUIET_HOURS_RELEASE,

    /**
     * Safe retry of failed notification deliveries with exponential backoff.
     */
    DELIVERY_RETRY,

    /**
     * Operational escalation alert for overdue or repeatedly failing jobs.
     */
    ESCALATION_REMINDER
}

