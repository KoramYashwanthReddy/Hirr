package com.hyrrapp.modules.billing.idempotency;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when an operation is in an ambiguous state (e.g. gateway timeout)
 * and cannot be safely retried without authoritative reconciliation.
 */
@ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
public class IdempotencyReconciliationRequiredException extends RuntimeException {

    private final String idempotencyKey;
    private final String resourceId;

    public IdempotencyReconciliationRequiredException(String idempotencyKey, String resourceId, String message) {
        super(String.format("Idempotency key '%s' requires reconciliation before retry: %s", idempotencyKey, message));
        this.idempotencyKey = idempotencyKey;
        this.resourceId = resourceId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getResourceId() {
        return resourceId;
    }
}
