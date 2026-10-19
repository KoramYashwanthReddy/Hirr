package com.hyrrapp.modules.billing.domain.exception;

/**
 * Thrown when attempting to schedule a plan change on a subscription that already
 * has an active pending scheduled plan change without first canceling or replacing it.
 */
public class PendingPlanChangeConflictException extends RuntimeException {
    public PendingPlanChangeConflictException(String message) {
        super(message);
    }
}
