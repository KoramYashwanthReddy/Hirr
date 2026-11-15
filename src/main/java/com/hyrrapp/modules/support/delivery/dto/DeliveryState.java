package com.hyrrapp.modules.support.delivery.dto;

import java.util.Set;

public enum DeliveryState {
    PENDING,
    PROCESSING,
    ACCEPTED_BY_PROVIDER,
    DELIVERED,
    RETRY_SCHEDULED,
    FAILED_RETRYABLE,
    FAILED_PERMANENT,
    DEAD_LETTERED,
    CANCELLED,
    UNKNOWN_OUTCOME;

    public boolean isTerminal() {
        return this == DELIVERED || this == CANCELLED;
    }

    public boolean canTransitionTo(DeliveryState target) {
        if (target == null || this == target) {
            return false;
        }
        return switch (this) {
            case PENDING -> target == PROCESSING || target == CANCELLED;
            case PROCESSING -> target == ACCEPTED_BY_PROVIDER
                    || target == DELIVERED
                    || target == FAILED_RETRYABLE
                    || target == FAILED_PERMANENT
                    || target == DEAD_LETTERED
                    || target == UNKNOWN_OUTCOME
                    || target == CANCELLED;
            case ACCEPTED_BY_PROVIDER -> target == DELIVERED
                    || target == FAILED_RETRYABLE
                    || target == FAILED_PERMANENT
                    || target == UNKNOWN_OUTCOME;
            case FAILED_RETRYABLE -> target == RETRY_SCHEDULED
                    || target == DEAD_LETTERED
                    || target == CANCELLED
                    || target == PROCESSING;
            case RETRY_SCHEDULED -> target == PROCESSING || target == CANCELLED || target == DEAD_LETTERED;
            case UNKNOWN_OUTCOME -> target == DELIVERED
                    || target == FAILED_PERMANENT
                    || target == DEAD_LETTERED
                    || target == RETRY_SCHEDULED;
            case DEAD_LETTERED -> target == RETRY_SCHEDULED || target == CANCELLED || target == PROCESSING;
            case FAILED_PERMANENT -> target == RETRY_SCHEDULED; // Authorized manual replay only
            case DELIVERED, CANCELLED -> false; // Terminal states
        };
    }
}

