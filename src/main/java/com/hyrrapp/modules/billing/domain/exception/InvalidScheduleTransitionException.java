package com.hyrrapp.modules.billing.domain.exception;

public class InvalidScheduleTransitionException extends RuntimeException {
    public InvalidScheduleTransitionException(String message) {
        super(message);
    }
}
