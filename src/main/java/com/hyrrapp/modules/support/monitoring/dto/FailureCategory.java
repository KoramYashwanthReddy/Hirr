package com.hyrrapp.modules.support.monitoring.dto;

public enum FailureCategory {
    VALIDATION_FAILURE,
    AUTHORIZATION_FAILURE,
    CONFIGURATION_FAILURE,
    BUSINESS_RULE_FAILURE,
    TRANSIENT_NETWORK_FAILURE,
    REMOTE_SERVICE_FAILURE,
    RATE_LIMITED,
    TIMEOUT,
    DATABASE_FAILURE,
    SERIALIZATION_FAILURE,
    CONTRACT_MISMATCH,
    IDEMPOTENCY_CONFLICT,
    RESOURCE_LIMIT,
    UNKNOWN_FAILURE;

    public static FailureCategory fromString(String category) {
        if (category == null || category.isBlank()) return UNKNOWN_FAILURE;
        try {
            return FailureCategory.valueOf(category.toUpperCase());
        } catch (IllegalArgumentException e) {
            String upper = category.toUpperCase();
            if (upper.contains("TIMEOUT")) return TIMEOUT;
            if (upper.contains("NETWORK") || upper.contains("CONNECT")) return TRANSIENT_NETWORK_FAILURE;
            if (upper.contains("AUTH")) return AUTHORIZATION_FAILURE;
            if (upper.contains("RATE")) return RATE_LIMITED;
            if (upper.contains("HTTP") || upper.contains("REMOTE") || upper.contains("SERVER")) return REMOTE_SERVICE_FAILURE;
            if (upper.contains("VALID")) return VALIDATION_FAILURE;
            if (upper.contains("IDEMP")) return IDEMPOTENCY_CONFLICT;
            return UNKNOWN_FAILURE;
        }
    }
}

