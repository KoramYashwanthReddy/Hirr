package com.hyrrapp.config.deployment;

/**
 * Exception thrown when application environment configuration, dependency settings,
 * or production deployment invariants fail startup validation.
 *
 * Designed to ensure diagnostics describe the invalid configuration property
 * without disclosing sensitive secret values.
 */
public class DeploymentConfigurationException extends IllegalStateException {

    private final String propertyName;

    public DeploymentConfigurationException(String propertyName, String message) {
        super(String.format("Deployment Configuration Failure on '%s': %s", propertyName, message));
        this.propertyName = propertyName;
    }

    public DeploymentConfigurationException(String propertyName, String message, Throwable cause) {
        super(String.format("Deployment Configuration Failure on '%s': %s", propertyName, message), cause);
        this.propertyName = propertyName;
    }

    public String getPropertyName() {
        return propertyName;
    }
}

