package com.hyrrapp.modules.messaging.reliability.enums;

/**
 * Remediation actions available for event reconciliation items (Module 36).
 */
public enum RepairAction {
    RE_ENQUEUE_OUTBOX,
    RECLAIM_LEASE,
    TRIGGER_REPLAY,
    DISCARD_POISON,
    MANUAL_INVESTIGATION_REQUIRED,
    NONE
}

