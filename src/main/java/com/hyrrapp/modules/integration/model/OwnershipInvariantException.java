package com.hyrrapp.modules.integration.model;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Thrown when an integration instance fails structural ownership invariants.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class OwnershipInvariantException extends RuntimeException {

    private final IntegrationScope scope;

    public OwnershipInvariantException(IntegrationScope scope, String message) {
        super(String.format("Ownership invariant violation for scope '%s': %s",
                scope != null ? scope.name() : "NULL", message));
        this.scope = scope;
    }

    public IntegrationScope getScope() {
        return scope;
    }
}
