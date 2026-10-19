package com.hyrrapp.modules.billing.entity;

/**
 * Lifecycle status of a plan change operation.
 */
public enum PlanChangeStatus {
    REQUESTED,
    AWAITING_PAYMENT,
    SCHEDULED,
    COMPLETED,
    CANCELED,
    FAILED
}
