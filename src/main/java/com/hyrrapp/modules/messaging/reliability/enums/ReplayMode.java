package com.hyrrapp.modules.messaging.reliability.enums;

/**
 * Replay execution modes for message recovery (Module 36).
 */
public enum ReplayMode {
    SINGLE_EVENT,
    FILTERED_BATCH,
    DRY_RUN
}

