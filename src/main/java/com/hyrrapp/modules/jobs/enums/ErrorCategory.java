package com.hyrrapp.modules.jobs.enums;

public enum ErrorCategory {
    TRANSIENT_NETWORK,
    TRANSIENT_TIMEOUT,
    TRANSIENT_RATE_LIMIT,
    DOWNSTREAM_SERVICE_UNAVAILABLE,
    PERMANENT_INVALID_INPUT,
    PERMANENT_UNAUTHORIZED,
    PERMANENT_SCHEMA_MISMATCH,
    UNKNOWN;

    public boolean isTransient() {
        return this == TRANSIENT_NETWORK ||
               this == TRANSIENT_TIMEOUT ||
               this == TRANSIENT_RATE_LIMIT ||
               this == DOWNSTREAM_SERVICE_UNAVAILABLE;
    }
}
