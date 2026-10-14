package com.hyrrapp.modules.integration.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Enterprise Integration Ownership Scope boundaries.
 * Enforces multi-tenancy and data isolation across HirrApp.
 */
public enum IntegrationScope {
    PLATFORM("Platform-wide administrative operations"),
    COMPANY("Company-level multi-tenant integrations"),
    PERSONAL_USER("Individual user-connected personal services"),
    SYSTEM("Internal core infrastructure and runtime services");

    private final String description;

    IntegrationScope(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    @JsonCreator
    public static IntegrationScope fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (IntegrationScope scope : values()) {
            if (scope.name().equalsIgnoreCase(value.trim())) {
                return scope;
            }
        }
        throw new IllegalArgumentException("Unknown integration scope: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
