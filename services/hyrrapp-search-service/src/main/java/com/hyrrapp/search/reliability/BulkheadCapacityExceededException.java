package com.hyrrapp.search.reliability;

import com.hyrrapp.search.api.SearchExecutionUnavailableException;

/**
 * Thrown when an invocation is rejected because concurrency limits for the bulkhead are exhausted.
 */
public class BulkheadCapacityExceededException extends SearchExecutionUnavailableException {

    private final String bulkheadName;

    public BulkheadCapacityExceededException(String bulkheadName) {
        super("Bulkhead concurrency limit saturated for '" + bulkheadName + "'");
        this.bulkheadName = bulkheadName;
    }

    public String getBulkheadName() {
        return bulkheadName;
    }
}

