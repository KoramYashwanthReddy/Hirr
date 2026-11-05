package com.hyrrapp.notification.enforcement;

import lombok.Builder;
import lombok.Getter;

/**
 * Module 28: Outcome of a Concurrency-Safe Quota Reservation Attempt.
 */
@Getter
@Builder
public class UsageReservationResult {

    private final boolean reserved;
    private final String reservationId;
    private final boolean idempotentReplay;
    private final String reasonCode;
    private final String message;

    public static UsageReservationResult success(String reservationId) {
        return UsageReservationResult.builder()
                .reserved(true)
                .reservationId(reservationId)
                .idempotentReplay(false)
                .reasonCode("RESERVED")
                .message("Quota units reserved successfully")
                .build();
    }

    public static UsageReservationResult idempotent(String reservationId) {
        return UsageReservationResult.builder()
                .reserved(true)
                .reservationId(reservationId)
                .idempotentReplay(true)
                .reasonCode("IDEMPOTENT_REPLAY")
                .message("Operation previously authorized; idempotent replay without double quota consumption")
                .build();
    }

    public static UsageReservationResult quotaExceeded(String message) {
        return UsageReservationResult.builder()
                .reserved(false)
                .reasonCode("USAGE_LIMIT_REACHED")
                .message(message)
                .build();
    }

    public static UsageReservationResult dependencyUnavailable(String message) {
        return UsageReservationResult.builder()
                .reserved(false)
                .reasonCode("ENFORCEMENT_DEPENDENCY_UNAVAILABLE")
                .message(message)
                .build();
    }
}

