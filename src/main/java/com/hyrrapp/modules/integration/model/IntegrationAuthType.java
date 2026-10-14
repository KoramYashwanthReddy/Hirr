package com.hyrrapp.modules.integration.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Authentication and authorization schemes used by integration providers.
 */
public enum IntegrationAuthType {
    OAUTH2("OAuth 2.0 Authorization Code Grant"),
    API_KEY("API Key / Bearer Secret Token"),
    WEBHOOK_HMAC("Webhook with HMAC Signature Verification"),
    BASIC_AUTH("HTTP Basic Authentication"),
    SYSTEM_INTERNAL("Direct In-Process / Kernel System Integration");

    private final String description;

    IntegrationAuthType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    @JsonCreator
    public static IntegrationAuthType fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (IntegrationAuthType type : values()) {
            if (type.name().equalsIgnoreCase(value.trim())) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown integration auth type: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
