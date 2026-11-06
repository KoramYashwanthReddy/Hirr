package com.hyrrapp.modules.resumeintelligence.orchestration.enums;

public enum ProcessingJobStatus {
    QUEUED,
    RUNNING,
    RETRY_WAIT,
    COMPLETED,
    FAILED,
    CANCELLED;

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }

    public boolean canBeCancelled() {
        return this == QUEUED || this == RUNNING || this == RETRY_WAIT;
    }

    public boolean canBeRetried() {
        return this == FAILED || this == CANCELLED;
    }
}

