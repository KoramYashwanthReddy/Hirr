package com.hyrrapp.modules.integration.adapter.core;

import lombok.Builder;
import lombok.Getter;

import java.util.UUID;

/**
 * Result of executing a provider-specific operation.
 */
@Getter
@Builder
public class AdapterOperationResult {

    private final boolean successful;
    private final String operation;
    private final String message;
    private final Object data;
    private final AdapterErrorCode errorCode;
    private final Long executionTimeMs;

    @Builder.Default
    private final String correlationId = UUID.randomUUID().toString();

    public static AdapterOperationResult success(String operation, String message, Object data, long executionTimeMs) {
        return AdapterOperationResult.builder()
                .successful(true)
                .operation(operation)
                .message(message)
                .data(data)
                .executionTimeMs(executionTimeMs)
                .build();
    }

    public static AdapterOperationResult failure(String operation, AdapterErrorCode errorCode, String message, long executionTimeMs) {
        return AdapterOperationResult.builder()
                .successful(false)
                .operation(operation)
                .errorCode(errorCode)
                .message(message)
                .executionTimeMs(executionTimeMs)
                .build();
    }
}
