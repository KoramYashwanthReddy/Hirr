package com.hyrrapp.modules.integration.adapter.core;

import com.hyrrapp.modules.integration.model.IntegrationCapability;

import java.util.Map;
import java.util.Set;

/**
 * Universal Integration Adapter contract for HirrApp's Enterprise Integration Platform.
 * Enables supported providers to implement authentication, connection validation,
 * API communication, capability discovery, error handling, and safe lifecycle operations
 * without coupling the core platform to individual providers.
 */
public interface IntegrationAdapter {

    /**
     * Unique, stable identifier matching the provider catalog (e.g. "slack", "greenhouse-ats").
     */
    String getProviderId();

    /**
     * Retrieves static and dynamic adapter metadata (capabilities, auth requirements, config schema).
     */
    AdapterMetadata getMetadata();

    /**
     * Returns the set of capabilities supported by this adapter.
     */
    default Set<IntegrationCapability> getSupportedCapabilities() {
        return getMetadata().getSupportedCapabilities();
    }

    /**
     * Checks whether the adapter supports a requested capability.
     */
    default boolean supportsCapability(IntegrationCapability capability) {
        return getSupportedCapabilities().contains(capability);
    }

    /**
     * Checks whether the adapter supports a named provider-specific operation.
     */
    default boolean supportsOperation(String operationName) {
        return getMetadata().getSupportedOperations().contains(operationName);
    }

    /**
     * Validates configuration parameters (draft or active) without executing external network calls.
     */
    AdapterConfigValidationResult validateConfiguration(Map<String, Object> configuration);

    /**
     * Validates connection to the external provider using credentials in context.
     */
    AdapterValidationResult validateConnection(AdapterExecutionContext context);

    /**
     * Executes a lightweight health check to determine operational status.
     */
    default AdapterValidationResult checkHealth(AdapterExecutionContext context) {
        return validateConnection(context);
    }

    /**
     * Executes a supported provider-specific operation (e.g. SEND_NOTIFICATION, SYNC_CANDIDATES).
     */
    AdapterOperationResult executeOperation(String operation, AdapterExecutionContext context, Map<String, Object> parameters);

    /**
     * Safely disconnects the integration, revoking external provider authorization when supported and requested.
     */
    AdapterOperationResult disconnect(AdapterExecutionContext context, boolean revokeExternalAuthorization);

    /**
     * Translates a raw provider exception or HTTP failure into a normalized AdapterException.
     */
    AdapterException normalizeError(Throwable throwable, String context);
}
