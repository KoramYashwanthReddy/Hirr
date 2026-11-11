package com.hyrrapp.modules.referral.credits.event;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Domain event published when credit lifecycle processing fails.
 */
@Value
@Builder
public class CreditLifecycleFailedEvent {

    String creditAwardReference;
    Long companyId;
    String operationType; // "MATURATION" or "EXPIRATION"
    String failureReason;
    int attemptCount;
    LocalDateTime failedAt;
}

