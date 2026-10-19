package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when a requested plan version is not found in the catalog.
 */
public class PlanVersionNotFoundException extends RuntimeException {

    public PlanVersionNotFoundException(Long versionId) {
        super(String.format("Plan version not found with ID: %d", versionId));
    }

    public PlanVersionNotFoundException(String message) {
        super(message);
    }
}
