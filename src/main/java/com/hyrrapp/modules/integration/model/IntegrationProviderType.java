package com.hyrrapp.modules.integration.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Technical architectural classification of integration providers.
 */
public enum IntegrationProviderType {
    EXTERNAL_SERVICE("External Third-Party SaaS Service"),
    INTERNAL_SERVICE("First-Party Internal Platform Service"),
    WEBHOOK_GATEWAY("Inbound / Outbound Webhook Delivery Gateway"),
    IDENTITY_PROVIDER("Enterprise Identity & Directory Provider");

    private final String description;

    IntegrationProviderType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    @JsonCreator
    public static IntegrationProviderType fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (IntegrationProviderType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown integration provider type: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
