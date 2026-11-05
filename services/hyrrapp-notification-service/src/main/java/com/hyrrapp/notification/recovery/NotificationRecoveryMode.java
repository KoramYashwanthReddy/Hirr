package com.hyrrapp.notification.recovery;

/**
 * Module 38: Operational disaster recovery modes for the notification microservice.
 * Controls dispatch gating, background worker sweeps, and reconciliation.
 */
public enum NotificationRecoveryMode {
    /**
     * Normal operational mode: all notification processing, dispatching, and background jobs active.
     */
    NORMAL,

    /**
     * Emergency / Disaster recovery in progress: database or infrastructure recovery underway.
     * Outbound dispatches, background sweepers, and event consumers paused.
     */
    RECOVERY_IN_PROGRESS,

    /**
     * Administrative pause: outgoing dispatches halted, but query APIs remain available.
     */
    DISPATCH_PAUSED,

    /**
     * Post-restoration reconciliation: auditing and reconciling in-flight notifications and delivery records.
     * Outbound dispatches remain paused to prevent duplicate delivery or email storms.
     */
    RECONCILIATION_IN_PROGRESS,

    /**
     * Post-recovery canary validation: dry-run or selective canary dispatch to verify health before full resumption.
     */
    RECOVERY_VALIDATION;

    public boolean isDispatchAllowed() {
        return this == NORMAL || this == RECOVERY_VALIDATION;
    }

    public boolean isWorkerProcessingAllowed() {
        return this == NORMAL;
    }
}

