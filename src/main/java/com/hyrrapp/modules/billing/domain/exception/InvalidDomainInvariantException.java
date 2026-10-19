package com.hyrrapp.modules.billing.domain.exception;

/**
 * Base domain exception for subscription domain invariant violations.
 */
public class InvalidDomainInvariantException extends RuntimeException {
    public InvalidDomainInvariantException(String message) {
        super(message);
    }

    public InvalidDomainInvariantException(String message, Throwable cause) {
        super(message, cause);
    }
}
