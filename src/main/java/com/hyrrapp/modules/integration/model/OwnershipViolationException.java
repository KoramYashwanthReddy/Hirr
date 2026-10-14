package com.hyrrapp.modules.integration.model;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when an authenticated user attempts an unauthorized ownership operation,
 * cross-tenant transfer, or action on a suspended tenant.
 */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class OwnershipViolationException extends RuntimeException {

    public OwnershipViolationException(String message) {
        super(message);
    }
}
