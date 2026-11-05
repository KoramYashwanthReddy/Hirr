package com.hyrrapp.search.reliability;

import com.hyrrapp.search.api.SearchExecutionUnavailableException;

/**
 * Thrown when an invocation is rejected because the target dependency's circuit breaker is OPEN.
 */
public class CircuitBreakerOpenException extends SearchExecutionUnavailableException {

    private final String dependencyName;

    public CircuitBreakerOpenException(String dependencyName) {
        super("Circuit breaker for dependency '" + dependencyName + "' is currently OPEN");
        this.dependencyName = dependencyName;
    }

    public String getDependencyName() {
        return dependencyName;
    }
}

