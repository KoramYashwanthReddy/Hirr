package com.hyrrapp.modules.billing.domain.exception;

public class TenantMismatchException extends InvalidDomainInvariantException {
    public TenantMismatchException(String message) {
        super(message);
    }
}
