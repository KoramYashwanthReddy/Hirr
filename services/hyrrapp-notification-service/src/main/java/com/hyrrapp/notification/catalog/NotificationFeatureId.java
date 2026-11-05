package com.hyrrapp.notification.catalog;

/**
 * Module 27: Canonical Notification Feature Identifiers.
 * Centralized, immutable enumeration of notification capabilities across HirrApp.
 */
public enum NotificationFeatureId {

    /**
     * Account security alerts, password changes, anomalous logins, administrative account actions.
     */
    AUTH_ACCOUNT_SECURITY,

    /**
     * Password reset requests and verification challenges.
     */
    AUTH_PASSWORD_RESET,

    /**
     * Candidate application submissions, recruiter status changes, and pipeline progressions.
     */
    RECRUITMENT_APPLICATION_UPDATE,

    /**
     * Interview scheduling, rescheduling, cancellations, and interviewer assignments.
     */
    INTERVIEW_SCHEDULING,

    /**
     * Time-sensitive countdown reminders before scheduled interviews.
     */
    INTERVIEW_REMINDER,

    /**
     * Company KYC, background verification cases, stage transitions, and SLA warnings.
     */
    VERIFICATION_GOVERNANCE,

    /**
     * Subscription activation, plan changes, payment confirmation, cancellation, and expiry alerts.
     */
    SUBSCRIPTION_LIFECYCLE,

    /**
     * Calendar events, invitations, acceptances, declinations, and scheduling updates.
     */
    CALENDAR_EVENT,

    /**
     * Periodic aggregated activity digests (daily/weekly).
     */
    COMMUNICATION_DIGEST,

    /**
     * Real-time WebSocket event signaling for active browser interactions.
     */
    MESSAGING_REALTIME,

    /**
     * Enterprise outbound webhook dispatch to customer endpoints.
     */
    ENTERPRISE_WEBHOOK,

    /**
     * Platform maintenance announcements, system broadcast messages, and general updates.
     */
    GENERAL_ANNOUNCEMENT
}

