package com.hyrrapp.common.contract.event.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Versioned Canonical Payload Contract for Subscription Lifecycle Events (Module 26).
 *
 * Grounded in Module 09 Event Envelope specifications and Module 26 Subscription Integration.
 * Carried across Kafka/messaging topics: hyrrapp.billing.lifecycle.v1
 *
 * Supported event types:
 * - subscription.created
 * - subscription.activated
 * - subscription.plan-changed
 * - subscription.cancellation-scheduled
 * - subscription.cancellation-reversed
 * - subscription.cancelled
 * - subscription.resumed
 * - subscription.expired
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SubscriptionLifecycleEventPayload {

    private Long subscriptionId;
    private Long companyId;
    private String planCode;
    private Integer planVersion;
    private String previousStatus;
    private String newStatus;
    private String transitionReason;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime cancelEffectiveAt;
    private String actorId;
    private String billingEmail;

    @Builder.Default
    private Instant occurredAt = Instant.now();
}

