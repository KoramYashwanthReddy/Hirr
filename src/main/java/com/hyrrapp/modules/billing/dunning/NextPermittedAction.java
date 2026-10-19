package com.hyrrapp.modules.billing.dunning;

/**
 * Next permitted action for an unsuccessful payment or recovery case.
 */
public enum NextPermittedAction {
    RETRY,
    UPDATE_PAYMENT_METHOD,
    CUSTOMER_AUTHENTICATION,
    RECONCILE,
    NONE
}
