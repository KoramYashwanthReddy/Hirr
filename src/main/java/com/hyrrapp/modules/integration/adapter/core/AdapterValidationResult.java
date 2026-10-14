package com.hyrrapp.modules.integration.adapter.core;

import com.hyrrapp.modules.integration.model.IntegrationHealthStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;

/**
 * Result of validating an external connection.
 */
@Getter
@Builder
public class AdapterValidationResult {

    private final boolean successful;
    private final IntegrationHealthStatus healthStatus;
    private final String statusMessage;
    private final String providerId;
    private final AdapterErrorCode errorCode;
    private final Long latencyMs;

    @Builder.Default
    private final LocalDateTime timestamp = LocalDateTime.now();

    @Builder.Default
    private final Map<String, Object> diagnosticDetails = Collections.emptyMap();

    public static AdapterValidationResult success(String providerId, String message, long latencyMs) {
        return AdapterValidationResult.builder()
                .successful(true)
                .healthStatus(IntegrationHealthStatus.HEALTHY)
                .providerId(providerId)
                .statusMessage(message)
                .latencyMs(latencyMs)
                .build();
    }

    public static AdapterValidationResult degraded(String providerId, String message, long latencyMs, Map<String, Object> details) {
        return AdapterValidationResult.builder()
                .successful(true)
                .healthStatus(IntegrationHealthStatus.DEGRADED)
                .providerId(providerId)
                .statusMessage(message)
                .latencyMs(latencyMs)
                .diagnosticDetails(details)
                .build();
    }

    public static AdapterValidationResult failure(String providerId, AdapterErrorCode errorCode, String message, long latencyMs) {
        return AdapterValidationResult.builder()
                .successful(false)
                .healthStatus(errorCode == AdapterErrorCode.PROVIDER_NOT_SUPPORTED ? IntegrationHealthStatus.UNKNOWN : IntegrationHealthStatus.UNHEALTHY)
                .providerId(providerId)
                .errorCode(errorCode)
                .statusMessage(message)
                .latencyMs(latencyMs)
                .build();
    }
}
