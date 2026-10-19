package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when an operation attempts to mutate immutable commercial fields on a published plan version.
 */
public class PlanVersionImmutableException extends RuntimeException {

    public PlanVersionImmutableException(String message) {
        super(message);
    }

    public PlanVersionImmutableException(Long versionId, String fieldName) {
        super(String.format("Cannot modify immutable field '%s' on published plan version %d. Create a new draft version instead.", fieldName, versionId));
    }
}
