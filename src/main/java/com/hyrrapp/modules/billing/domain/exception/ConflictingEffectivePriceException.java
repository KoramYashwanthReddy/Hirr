package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when an effective-date range overlaps with an existing active price record, creating resolution ambiguity.
 */
public class ConflictingEffectivePriceException extends RuntimeException {

    public ConflictingEffectivePriceException(String message) {
        super(message);
    }
}
