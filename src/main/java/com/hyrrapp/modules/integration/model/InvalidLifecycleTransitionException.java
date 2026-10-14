package com.hyrrapp.modules.integration.model;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception thrown when a requested integration lifecycle transition violates the state machine.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidLifecycleTransitionException extends RuntimeException {

    private final IntegrationLifecycleState fromState;
    private final IntegrationLifecycleState toState;

    public InvalidLifecycleTransitionException(IntegrationLifecycleState fromState, IntegrationLifecycleState toState) {
        super(String.format("Invalid integration lifecycle transition from '%s' to '%s'. This state transition is not permitted.",
                fromState != null ? fromState.name() : "NULL",
                toState != null ? toState.name() : "NULL"));
        this.fromState = fromState;
        this.toState = toState;
    }

    public IntegrationLifecycleState getFromState() {
        return fromState;
    }

    public IntegrationLifecycleState getToState() {
        return toState;
    }
}
