package com.hyrrapp.modules.integration.model;

/**
 * Event types for integration lifecycle and configuration activity logs.
 */
public enum IntegrationActivityType {
    INSTANCE_CREATED("Integration instance registered"),
    STATUS_CHANGED("Lifecycle status transition applied"),
    METADATA_UPDATED("Configuration parameters updated"),
    INSTANCE_ENABLED("Integration resumed / enabled"),
    INSTANCE_DISABLED("Integration paused / disabled"),
    DISCONNECTED("External connection severed and revoked"),
    DECOMMISSIONED("Integration decommissioned and retired"),
    REVALIDATED("Connection re-validated against provider"),
    REAUTHORIZED("Authorization refreshed or updated"),
    DELETED("Integration instance purged"),
    OWNERSHIP_TRANSFERRED("Integration ownership transferred"),
    OWNERSHIP_VERIFIED("Ownership invariants and tenant boundaries verified"),
    SYNCHRONIZATION_COMPLETED("Synchronization and import run completed");

    private final String description;

    IntegrationActivityType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
