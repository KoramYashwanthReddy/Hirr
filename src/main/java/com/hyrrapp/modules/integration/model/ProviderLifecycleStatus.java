package com.hyrrapp.modules.integration.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Provider catalog registry lifecycle statuses (Module 05).
 */
public enum ProviderLifecycleStatus {
    DRAFT("Draft provider definition under development - visible only to Platform Administrators"),
    ACTIVE("Operational provider available in catalog for authorized scopes"),
    DEPRECATED("Legacy provider displayed with deprecation warning; no new connections permitted without override"),
    DISABLED("Disabled provider definition - not available for connections or ordinary catalog view");

    private final String description;

    ProviderLifecycleStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    /**
     * Determines whether the provider is discoverable in catalog searches for regular users.
     */
    public boolean isDiscoverableForOrdinaryUsers() {
        return this == ACTIVE || this == DEPRECATED;
    }

    @JsonCreator
    public static ProviderLifecycleStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (ProviderLifecycleStatus status : values()) {
            if (status.name().equalsIgnoreCase(value.trim())) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown provider lifecycle status: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
