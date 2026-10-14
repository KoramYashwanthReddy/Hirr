package com.hyrrapp.modules.integration.environment.model;

public enum EnvironmentType {
    DEVELOPMENT("Development / Sandbox"),
    TESTING("Testing / QA"),
    STAGING("Staging / Pre-Production"),
    PRODUCTION("Production / Live"),
    CUSTOM("Custom Environment");

    private final String description;

    EnvironmentType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
