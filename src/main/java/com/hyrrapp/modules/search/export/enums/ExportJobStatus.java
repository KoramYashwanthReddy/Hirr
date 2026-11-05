package com.hyrrapp.modules.search.export.enums;

public enum ExportJobStatus {
    REQUESTED,
    PENDING,
    RUNNING,
    COMPLETED,
    COMPLETED_WITH_WARNINGS,
    FAILED,
    CANCELLED,
    EXPIRED;

    public boolean isTerminal() {
        return this == COMPLETED || this == COMPLETED_WITH_WARNINGS || this == FAILED || this == CANCELLED || this == EXPIRED;
    }
}

