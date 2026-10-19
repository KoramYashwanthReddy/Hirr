package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when a plan change request violates domain constraints or validation rules
 * (e.g., cross-audience change, incompatible currencies, inactive subscription, invalid plan).
 */
public class PlanChangeValidationException extends RuntimeException {
    public PlanChangeValidationException(String message) {
        super(message);
    }
}
