package com.hyrrapp.modules.billing.domain.exception;

public class TenantAccessViolationException extends RuntimeException {
    public TenantAccessViolationException(String message) {
        super(message);
    }
}
