package com.hyrrapp.modules.integration.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Enterprise Integration Connection Lifecycle state machine.
 */
public enum IntegrationLifecycleState {
    DISCOVERED("Provider discovered in catalog"),
    NOT_CONFIGURED("Integration known but not configured"),
    CONFIGURING("Configuration in progress"),
    PENDING_AUTHORIZATION("Awaiting external OAuth/credential consent"),
    CONNECTED("Active, authorized, and operational"),
    DEGRADED("Connected but experiencing rate limits or degraded performance"),
    DISABLED("Temporarily disabled by administrator or user"),
    DISCONNECTING("Teardown and revocation in progress"),
    DISCONNECTED("Connection terminated and credentials purged"),
    DECOMMISSIONED("Integration retired and decommissioned"),
    ERROR("Integration failed due to invalid credentials, network or API errors");

    private final String description;

    IntegrationLifecycleState(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    @JsonCreator
    public static IntegrationLifecycleState fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (IntegrationLifecycleState state : values()) {
            if (state.name().equalsIgnoreCase(value.trim())) {
                return state;
            }
        }
        throw new IllegalArgumentException("Unknown integration lifecycle state: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
