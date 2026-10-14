package com.hyrrapp.modules.integration.resilience;

/**
 * Standard Circuit Breaker States.
 */
public enum CircuitState {
    CLOSED,
    OPEN,
    HALF_OPEN
}
