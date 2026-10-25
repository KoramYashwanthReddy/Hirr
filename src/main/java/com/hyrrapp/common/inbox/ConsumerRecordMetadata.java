package com.hyrrapp.common.inbox;

import lombok.Builder;

/**
 * Metadata associated with an incoming Kafka record and its CloudEvents envelope (Module 21).
 */
@Builder(toBuilder = true)
public record ConsumerRecordMetadata(
        String eventId,
        String consumerName,
        String eventType,
        Integer eventVersion,
        String topic,
        Integer partitionId,
        Long kafkaOffset,
        String messageKey,
        String aggregateId,
        Long aggregateVersion,
        String tenantId,
        String metadata
) {
    public ConsumerRecordMetadata {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId must not be null or blank");
        }
        if (consumerName == null || consumerName.isBlank()) {
            throw new IllegalArgumentException("consumerName must not be null or blank");
        }
    }
}
