package com.hyrrapp.modules.support.delivery.dto;

public enum FailureClassification {
    TRANSIENT_NETWORK(true, false, false),
    PROVIDER_THROTTLED(true, false, false),
    SERVICE_UNAVAILABLE(true, false, false),
    INVALID_RECIPIENT(false, true, false),
    PROVIDER_REJECTED(false, true, false),
    SESSION_EXPIRED(false, true, false),
    TERMINAL_POLICY_VIOLATION(false, true, false),
    AMBIGUOUS_TIMEOUT(false, false, true),
    UNCLASSIFIED(false, false, false);

    private final boolean retryable;
    private final boolean permanent;
    private final boolean ambiguous;

    FailureClassification(boolean retryable, boolean permanent, boolean ambiguous) {
        this.retryable = retryable;
        this.permanent = permanent;
        this.ambiguous = ambiguous;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public boolean isPermanent() {
        return permanent;
    }

    public boolean isAmbiguous() {
        return ambiguous;
    }

    public static FailureClassification fromHttpStatus(int statusCode, String errorSnippet) {
        if (statusCode == 429) {
            return PROVIDER_THROTTLED;
        }
        if (statusCode >= 500 && statusCode <= 504) {
            return SERVICE_UNAVAILABLE;
        }
        if (statusCode == 400 || statusCode == 404 || statusCode == 422) {
            return INVALID_RECIPIENT;
        }
        if (statusCode == 401 || statusCode == 403) {
            return PROVIDER_REJECTED;
        }
        if (statusCode == 408 || statusCode == 504) {
            return TRANSIENT_NETWORK;
        }
        if (errorSnippet != null) {
            String lower = errorSnippet.toLowerCase();
            if (lower.contains("timeout") || lower.contains("connection reset") || lower.contains("connectexception")) {
                return TRANSIENT_NETWORK;
            }
            if (lower.contains("rate limit") || lower.contains("throttle") || lower.contains("quota exceeded")) {
                return PROVIDER_THROTTLED;
            }
            if (lower.contains("invalid recipient") || lower.contains("mailbox not found") || lower.contains("user unknown")) {
                return INVALID_RECIPIENT;
            }
            if (lower.contains("session expired") || lower.contains("websocket closed") || lower.contains("handshake expired")) {
                return SESSION_EXPIRED;
            }
            if (lower.contains("spam") || lower.contains("blocked") || lower.contains("rejected")) {
                return PROVIDER_REJECTED;
            }
        }
        return UNCLASSIFIED;
    }
}

