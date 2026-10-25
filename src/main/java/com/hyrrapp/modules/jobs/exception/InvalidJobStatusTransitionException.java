package com.hyrrapp.modules.jobs.exception;

import com.hyrrapp.common.exception.BadRequestException;

/**
 * Exception thrown when attempting an invalid or forbidden job lifecycle status transition.
 * Extends BadRequestException to preserve existing exception hierarchy compatibility
 * while carrying ErrorCode.INVALID_STATUS_TRANSITION.
 */
public class InvalidJobStatusTransitionException extends BadRequestException {

    private final String fromStatus;
    private final String toStatus;

    public InvalidJobStatusTransitionException(String message) {
        super(message);
        this.fromStatus = null;
        this.toStatus = null;
    }

    public InvalidJobStatusTransitionException(String fromStatus, String toStatus, String reason) {
        super(String.format("Cannot transition job from %s to %s%s", 
                fromStatus, toStatus, reason != null && !reason.isBlank() ? ": " + reason : ""));
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
    }

    public String getFromStatus() {
        return fromStatus;
    }

    public String getToStatus() {
        return toStatus;
    }
}
