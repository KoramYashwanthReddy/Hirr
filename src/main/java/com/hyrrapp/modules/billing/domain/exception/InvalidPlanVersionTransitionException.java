package com.hyrrapp.modules.billing.domain.exception;

import com.hyrrapp.modules.billing.entity.PlanVersionStatus;

/**
 * Thrown when an illegal lifecycle transition is attempted on a plan version.
 */
public class InvalidPlanVersionTransitionException extends RuntimeException {

    private final PlanVersionStatus currentStatus;
    private final PlanVersionStatus targetStatus;

    public InvalidPlanVersionTransitionException(PlanVersionStatus currentStatus, PlanVersionStatus targetStatus) {
        super(String.format("Invalid plan version transition from %s to %s", currentStatus, targetStatus));
        this.currentStatus = currentStatus;
        this.targetStatus = targetStatus;
    }

    public InvalidPlanVersionTransitionException(String message) {
        super(message);
        this.currentStatus = null;
        this.targetStatus = null;
    }

    public PlanVersionStatus getCurrentStatus() {
        return currentStatus;
    }

    public PlanVersionStatus getTargetStatus() {
        return targetStatus;
    }
}
