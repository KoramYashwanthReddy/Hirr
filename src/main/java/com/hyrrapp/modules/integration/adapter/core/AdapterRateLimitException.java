package com.hyrrapp.modules.integration.adapter.core;

import lombok.Getter;

import java.time.Duration;

@Getter
public class AdapterRateLimitException extends AdapterException {

    private final Duration retryAfter;

    public AdapterRateLimitException(String providerId, String message, Duration retryAfter, String correlationId) {
        super(AdapterErrorCode.RATE_LIMITED, providerId, message, null, 429, correlationId, null);
        this.retryAfter = retryAfter;
    }
}
