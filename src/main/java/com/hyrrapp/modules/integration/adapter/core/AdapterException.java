package com.hyrrapp.modules.integration.adapter.core;

import lombok.Getter;

import java.util.Collections;
import java.util.Map;

/**
 * Normalized exception thrown by integration adapters when communicating with external providers.
 */
@Getter
public class AdapterException extends RuntimeException {

    private final AdapterErrorCode errorCode;
    private final String providerId;
    private final boolean retryable;
    private final Integer httpStatusCode;
    private final String correlationId;
    private final Map<String, Object> details;

    public AdapterException(AdapterErrorCode errorCode,
                            String providerId,
                            String message,
                            Throwable cause,
                            Integer httpStatusCode,
                            String correlationId,
                            Map<String, Object> details) {
        super(message, cause);
        this.errorCode = errorCode != null ? errorCode : AdapterErrorCode.INTERNAL_INTEGRATION_ERROR;
        this.providerId = providerId;
        this.retryable = this.errorCode.isRetryable();
        this.httpStatusCode = httpStatusCode != null ? httpStatusCode : this.errorCode.getHttpStatus().value();
        this.correlationId = correlationId;
        this.details = details != null ? details : Collections.emptyMap();
    }

    public AdapterException(AdapterErrorCode errorCode, String providerId, String message) {
        this(errorCode, providerId, message, null, null, null, null);
    }

    public AdapterException(AdapterErrorCode errorCode, String providerId, String message, Throwable cause) {
        this(errorCode, providerId, message, cause, null, null, null);
    }
}
