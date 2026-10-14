package com.hyrrapp.modules.integration.apikey.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum ApiKeyStatus {
    ACTIVE("Key is active and authenticated requests are permitted"),
    REVOKED("Key was explicitly revoked and cannot be used"),
    EXPIRED("Key reached its expiration timestamp and cannot be used");

    private final String description;

    ApiKeyStatus(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    @JsonCreator
    public static ApiKeyStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        for (ApiKeyStatus status : values()) {
            if (status.name().equalsIgnoreCase(value.trim())) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown API key status: " + value);
    }

    @JsonValue
    public String toValue() {
        return this.name();
    }
}
