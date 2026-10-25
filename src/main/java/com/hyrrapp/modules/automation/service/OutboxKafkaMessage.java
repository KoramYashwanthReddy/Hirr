package com.hyrrapp.modules.automation.service;

import java.time.Instant;
import java.util.Map;

/**
 * Encapsulates an outbound message prepared for Kafka transport by the Outbox Relay.
 */
public record OutboxKafkaMessage(
        String topic,
        String partitionKey,
        String eventId,
        String eventType,
        Integer eventVersion,
        String aggregateType,
        Long aggregateId,
        String tenantId,
        String correlationId,
        String causationId,
        Instant occurredAt,
        Map<String, String> headers,
        String payloadJson
) {}
