package com.hyrrapp.modules.resumeintelligence.orchestration.enums;

public enum ProcessingStageStatus {
    PENDING,
    READY,
    RUNNING,
    COMPLETED,
    FAILED,
    SKIPPED,
    RETRY_WAIT,
    CANCELLED;

    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == SKIPPED || this == CANCELLED;
    }

    public boolean isSuccess() {
        return this == COMPLETED || this == SKIPPED;
    }
}

