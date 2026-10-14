package com.hyrrapp.modules.integration.adapter.providers;

import com.hyrrapp.modules.integration.adapter.core.*;
import com.hyrrapp.modules.integration.dto.ConfigFieldSchemaDto;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

/**
 * Base abstract class for integration adapters providing common validation,
 * error normalization, and timing utilities.
 */
@Slf4j
public abstract class AbstractIntegrationAdapter implements IntegrationAdapter {

    protected final AdapterMetadata metadata;

    protected AbstractIntegrationAdapter(AdapterMetadata metadata) {
        this.metadata = Objects.requireNonNull(metadata, "AdapterMetadata cannot be null");
    }

    @Override
    public String getProviderId() {
        return metadata.getProviderId();
    }

    @Override
    public AdapterMetadata getMetadata() {
        return metadata;
    }

    @Override
    public AdapterConfigValidationResult validateConfiguration(Map<String, Object> configuration) {
        List<String> errors = new ArrayList<>();
        Map<String, String> fieldErrors = new HashMap<>();

        if (configuration == null) {
            configuration = Collections.emptyMap();
        }

        for (ConfigFieldSchemaDto field : metadata.getConfigFields()) {
            Object val = configuration.get(field.getKey());
            if (field.isRequired() && (val == null || String.valueOf(val).trim().isEmpty())) {
                errors.add("Required field missing: " + field.getLabel());
                fieldErrors.put(field.getKey(), field.getLabel() + " is required");
            }
        }

        validateCustomConfiguration(configuration, errors, fieldErrors);

        if (errors.isEmpty() && fieldErrors.isEmpty()) {
            return AdapterConfigValidationResult.success(metadata.getConfigFields());
        } else {
            return AdapterConfigValidationResult.failure(errors, fieldErrors, metadata.getConfigFields());
        }
    }

    /**
     * Subclasses override to provide provider-specific field validation.
     */
    protected void validateCustomConfiguration(Map<String, Object> configuration,
                                               List<String> errors,
                                               Map<String, String> fieldErrors) {
        // default no-op
    }

    @Override
    public AdapterException normalizeError(Throwable throwable, String context) {
        if (throwable instanceof AdapterException adapterException) {
            return adapterException;
        }

        String msg = throwable != null ? throwable.getMessage() : "Unknown external error";
        log.warn("Adapter [{}] normalized unhandled error during {}: {}", getProviderId(), context, msg);

        return new AdapterException(
                AdapterErrorCode.INTERNAL_INTEGRATION_ERROR,
                getProviderId(),
                "Failure during " + context + ": " + sanitizeErrorMessage(msg),
                throwable
        );
    }

    protected String sanitizeErrorMessage(String message) {
        if (message == null) return "An error occurred";
        return message.replaceAll("(?i)(client_secret|token|password|key)=\\S+", "$1=***");
    }
}
