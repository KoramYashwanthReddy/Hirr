package com.hyrrapp.common.communication.resilience;

/**
 * Operational states of an internal service circuit breaker (Module 06).
 */
public enum CircuitState {
    /**
     * Normal operational state. Requests flow freely. Failures are tracked.
     */
    CLOSED(0),

    /**
     * Trial/probe state. Bounded trial calls permitted to test downstream recovery.
     */
    HALF_OPEN(1),

    /**
     * Tripped state. Downstream service deemed unavailable. Fast-fails without network calls.
     */
    OPEN(2);

    private final int stateCode;

    CircuitState(int stateCode) {
        this.stateCode = stateCode;
    }

    public int getStateCode() {
        return stateCode;
    }
}
