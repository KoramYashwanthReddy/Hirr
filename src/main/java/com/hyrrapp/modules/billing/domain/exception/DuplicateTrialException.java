package com.hyrrapp.modules.billing.domain.exception;

public class DuplicateTrialException extends RuntimeException {
    public DuplicateTrialException(String message) {
        super(message);
    }
}
