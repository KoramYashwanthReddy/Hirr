package com.hyrrapp.common.communication.resilience;

import lombok.Getter;

/**
 * Thrown when an internal service bulkhead rejects a call because concurrency capacity is saturated.
 */
@Getter
public class BulkheadFullException extends RuntimeException {

    private final String targetService;
    private final int maxConcurrentCalls;

    public BulkheadFullException(String targetService, int maxConcurrentCalls) {
        super(String.format("Bulkhead concurrency saturated for service '%s' (max=%d). Request rejected.",
                targetService, maxConcurrentCalls));
        this.targetService = targetService;
        this.maxConcurrentCalls = maxConcurrentCalls;
    }
}
