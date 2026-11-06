package com.hyrrapp.modules.resumeintelligence.orchestration.enums;

public enum FailureCategory {
    TRANSIENT_INFRASTRUCTURE(true),
    DATABASE_CONNECTIVITY(true),
    RESOURCE_EXHAUSTION(true),
    INVALID_DOCUMENT(false),
    UNSUPPORTED_FORMAT(false),
    SECURITY_SCAN_REJECTION(false),
    AUTHORIZATION_FAILURE(false),
    INTERNAL_PROCESSING_DEFECT(false),
    UNKNOWN(false);

    private final boolean retryable;

    FailureCategory(boolean retryable) {
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public static FailureCategory classify(Throwable throwable) {
        if (throwable == null) {
            return UNKNOWN;
        }
        String msg = throwable.getMessage() != null ? throwable.getMessage().toLowerCase() : "";
        String className = throwable.getClass().getName().toLowerCase();

        if (className.contains("timeout") || className.contains("socket") || msg.contains("connection reset") || msg.contains("timeout")) {
            return TRANSIENT_INFRASTRUCTURE;
        }
        if (className.contains("sql") || className.contains("dataaccess") || className.contains("jdbc") || msg.contains("database") || msg.contains("connection")) {
            return DATABASE_CONNECTIVITY;
        }
        if (className.contains("outofmemory") || msg.contains("memory") || msg.contains("heap space")) {
            return RESOURCE_EXHAUSTION;
        }
        if (msg.contains("security") || msg.contains("virus") || msg.contains("malware") || msg.contains("forbidden payload")) {
            return SECURITY_SCAN_REJECTION;
        }
        if (msg.contains("access denied") || msg.contains("unauthorized") || msg.contains("forbidden") || className.contains("securityexception")) {
            return AUTHORIZATION_FAILURE;
        }
        if (msg.contains("corrupt") || msg.contains("invalid document") || msg.contains("empty document") || msg.contains("cannot parse")) {
            return INVALID_DOCUMENT;
        }
        if (msg.contains("unsupported format") || msg.contains("format not supported") || msg.contains("mime type")) {
            return UNSUPPORTED_FORMAT;
        }
        if (throwable instanceof IllegalArgumentException) {
            return INVALID_DOCUMENT;
        }
        return INTERNAL_PROCESSING_DEFECT;
    }
}

