package com.hyrrapp.common.event;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable audit record representing a dead-lettered / quarantined event (Module 15).
 * Enables operations to investigate, analyze, and replay failed messages safely.
 */
@Getter
@ToString
@Builder
public class QuarantinedEventRecord {

    @Builder.Default
    private final String quarantineId = UUID.randomUUID().toString();

    private final String eventId;
    private final String eventType;
    private final int eventVersion;
    private final String producer;
    private final Long tenantId;
    private final String correlationId;
    private final String consumerName;
    private final String failureReason;
    private final String errorDetails;
    private final String payloadJson;
    private final int attemptCount;

    @Builder.Default
    private final Instant quarantinedAt = Instant.now();
}
