package com.hyrrapp.modules.messaging.reliability.enums;

/**
 * Lifecycle states of dead-lettered messages in quarantine (Module 36).
 */
public enum DeadLetterStatus {
    DEAD_LETTERED,
    QUARANTINED,
    REPLAY_PENDING,
    REPLAYING,
    REPLAYED,
    DISCARDED,
    RESOLVED
}

