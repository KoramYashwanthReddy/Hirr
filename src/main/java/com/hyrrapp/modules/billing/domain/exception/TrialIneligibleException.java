package com.hyrrapp.modules.billing.domain.exception;

public class TrialIneligibleException extends RuntimeException {
    public TrialIneligibleException(String message) {
        super(message);
    }
}
