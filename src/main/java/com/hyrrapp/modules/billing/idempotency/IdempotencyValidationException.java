package com.hyrrapp.modules.billing.idempotency;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when an idempotency key is missing, empty, or violates format/length constraints.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class IdempotencyValidationException extends RuntimeException {

    public IdempotencyValidationException(String message) {
        super(message);
    }
}
