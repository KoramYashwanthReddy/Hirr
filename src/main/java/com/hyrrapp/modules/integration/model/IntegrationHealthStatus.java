package com.hyrrapp.modules.integration.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Health status of an integration instance connection.
 * Distinguishes operational health from administrative availability and lifecycle state.
 */
public enum IntegrationHealthStatus {
    UNKNOWN("Health check not yet executed"),
    HEALTHY("Operational, responding normally with valid credentials"),
    DEGRADED("Experiencing high latency, partial rate limiting, or minor issues"),
    UNHEALTHY("Connection failed, invalid credentials, or provider unreachable");

    private final String description;

    IntegrationHealthStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    @JsonCreator
    public static IntegrationHealthStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return UNKNOWN;
        }
        for (IntegrationHealthStatus s : values()) {
            if (s.name().equalsIgnoreCase(value.trim())) {
                return s;
            }
        }
        return UNKNOWN;
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
