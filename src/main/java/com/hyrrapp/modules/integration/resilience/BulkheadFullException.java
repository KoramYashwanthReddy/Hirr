package com.hyrrapp.modules.integration.resilience;

import com.hyrrapp.common.exception.BusinessException;
import lombok.Getter;

/**
 * Thrown when outbound requests exceed the bulkhead concurrency limit for a provider.
 */
@Getter
public class BulkheadFullException extends BusinessException {

    private final String bulkheadKey;
    private final int maxConcurrency;

    public BulkheadFullException(String bulkheadKey, int maxConcurrency) {
        super(String.format("Bulkhead concurrency limit reached for '%s' (max %d concurrent requests). Request rejected to prevent thread exhaustion.",
                bulkheadKey, maxConcurrency));
        this.bulkheadKey = bulkheadKey;
        this.maxConcurrency = maxConcurrency;
    }
}
