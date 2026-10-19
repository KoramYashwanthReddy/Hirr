package com.hyrrapp.modules.billing.idempotency;

/**
 * Types of financial or state-altering billing operations protected by the Idempotency Engine.
 */
public enum IdempotencyOperationType {
    CHECKOUT_CREATE,
    CHECKOUT_COMPLETE,
    PAYMENT_EXECUTE,
    SUBSCRIPTION_ACTIVATE,
    SUBSCRIPTION_RENEW,
    SUBSCRIPTION_PLAN_CHANGE,
    REFUND_PROCESS,
    INVOICE_GENERATE,
    CREDIT_LEDGER_ADJUST,
    ADDON_PURCHASE,
    SEAT_ALLOCATE,
    USAGE_RECORD,
    CONTRACT_PUBLISH,
    EXCEPTION_APPLY
}
