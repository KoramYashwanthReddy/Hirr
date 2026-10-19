package com.hyrrapp.modules.billing.idempotency;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when an idempotency key is submitted with a request payload/fingerprint
 * different from the original registered request.
 */
@ResponseStatus(HttpStatus.CONFLICT)
public class IdempotencyConflictException extends RuntimeException {

    private final String idempotencyKey;
    private final String existingFingerprint;
    private final String incomingFingerprint;

    public IdempotencyConflictException(String idempotencyKey, String existingFingerprint, String incomingFingerprint) {
        super(String.format("Idempotency conflict: Key '%s' was previously registered with a different request payload.", idempotencyKey));
        this.idempotencyKey = idempotencyKey;
        this.existingFingerprint = existingFingerprint;
        this.incomingFingerprint = incomingFingerprint;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getExistingFingerprint() {
        return existingFingerprint;
    }

    public String getIncomingFingerprint() {
        return incomingFingerprint;
    }
}
