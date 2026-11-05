package com.hyrrapp.search.reliability;

/**
 * Lifecycle states of the HUSP search circuit breaker (Module 48).
 */
public enum CircuitBreakerState {
    /** Normal operating state: all requests pass through. */
    CLOSED,

    /** Tripped state: requests fail fast without invoking the downstream dependency. */
    OPEN,

    /** Recovery evaluation state: a bounded number of canary calls probe dependency health. */
    HALF_OPEN
}

