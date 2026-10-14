package com.hyrrapp.modules.integration.environment.model;

public enum ConfigAuditOperationType {
    ENVIRONMENT_CREATED("Integration environment created"),
    ENVIRONMENT_UPDATED("Integration environment metadata updated"),
    ENVIRONMENT_ARCHIVED("Integration environment archived"),
    CONFIGURATION_CREATED("Draft configuration created"),
    CONFIGURATION_UPDATED("Configuration parameters updated"),
    CONFIGURATION_VALIDATED("Configuration validation executed"),
    CONFIGURATION_ACTIVATED("Configuration activated into runtime"),
    CONFIGURATION_DEACTIVATED("Active configuration deactivated"),
    CONFIGURATION_ROLLBACK("Configuration rolled back to previous valid version"),
    CONFIGURATION_PROMOTION_REQUESTED("Configuration promotion requested"),
    CONFIGURATION_PROMOTION_COMPLETED("Configuration promotion completed successfully"),
    CONFIGURATION_PROMOTION_FAILED("Configuration promotion failed"),
    CONFIGURATION_ACCESS_DENIED("Configuration access or promotion denied");

    private final String description;

    ConfigAuditOperationType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
