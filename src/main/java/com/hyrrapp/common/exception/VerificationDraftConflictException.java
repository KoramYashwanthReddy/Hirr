package com.hyrrapp.common.exception;

import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class VerificationDraftConflictException extends RuntimeException {
    private final String stageKey;
    private final Long currentVersion;
    private final Long expectedVersion;
    private final LocalDateTime lastSavedAt;

    public VerificationDraftConflictException(String stageKey, Long currentVersion, Long expectedVersion, LocalDateTime lastSavedAt, String message) {
        super(message);
        this.stageKey = stageKey;
        this.currentVersion = currentVersion;
        this.expectedVersion = expectedVersion;
        this.lastSavedAt = lastSavedAt;
    }

    public VerificationDraftConflictException(String stageKey, Long currentVersion, LocalDateTime lastSavedAt, String message) {
        this(stageKey, currentVersion, null, lastSavedAt, message);
    }
}
