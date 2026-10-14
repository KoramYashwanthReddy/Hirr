package com.hyrrapp.modules.integration.adapter.core;

public class AdapterTimeoutException extends AdapterException {

    public AdapterTimeoutException(String providerId, String message, Throwable cause, String correlationId) {
        super(AdapterErrorCode.CONNECTION_TIMEOUT, providerId, message, cause, 504, correlationId, null);
    }
}
