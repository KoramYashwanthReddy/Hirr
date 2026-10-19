package com.hyrrapp.modules.billing.idempotency;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when an operation associated with an idempotency key is currently in progress.
 */
@ResponseStatus(HttpStatus.CONFLICT)
public class IdempotencyInProgressException extends RuntimeException {

    private final String idempotencyKey;

    public IdempotencyInProgressException(String idempotencyKey) {
        super(String.format("Operation with idempotency key '%s' is currently being processed by another request.", idempotencyKey));
        this.idempotencyKey = idempotencyKey;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}
