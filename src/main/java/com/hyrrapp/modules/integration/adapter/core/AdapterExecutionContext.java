package com.hyrrapp.modules.integration.adapter.core;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.Builder;
import lombok.Getter;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Encapsulates the execution context for an adapter operation.
 * Keeps credentials in-memory and isolates tenant boundaries.
 */
@Getter
@Builder
public class AdapterExecutionContext {

    private final Long instanceId;
    private final String providerId;
    private final String instanceName;
    private final IntegrationScope scope;
    private final Long companyId;
    private final Long userId;

    @Builder.Default
    private final Map<String, Object> configuration = new HashMap<>();

    @Builder.Default
    private final Map<String, String> credentials = new HashMap<>();

    @Builder.Default
    private final String correlationId = UUID.randomUUID().toString();

    private final String performedBy;

    public Map<String, Object> getConfiguration() {
        return configuration != null ? Collections.unmodifiableMap(configuration) : Collections.emptyMap();
    }

    public Map<String, String> getCredentials() {
        return credentials != null ? Collections.unmodifiableMap(credentials) : Collections.emptyMap();
    }

    public String getCredential(String key) {
        return credentials != null ? credentials.get(key) : null;
    }

    public Object getConfigValue(String key) {
        return configuration != null ? configuration.get(key) : null;
    }

    public String getConfigString(String key) {
        Object val = getConfigValue(key);
        return val != null ? String.valueOf(val).trim() : null;
    }
}
