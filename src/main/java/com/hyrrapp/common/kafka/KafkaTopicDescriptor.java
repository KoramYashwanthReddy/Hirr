package com.hyrrapp.common.kafka;

import java.util.List;

/**
 * Metadata descriptor defining topic governance, durability, partitioning, and ownership contracts.
 */
public record KafkaTopicDescriptor(
        String topicName,
        String owningDomain,
        String producingService,
        List<String> consumingServices,
        int partitionCount,
        int replicationFactor,
        int minInSyncReplicas,
        long retentionMs,
        String cleanupPolicy,
        String partitionKey,
        List<String> supportedEventTypes,
        String retryTopicName,
        String deadLetterTopicName
) {
    public KafkaTopicDescriptor {
        if (topicName == null || topicName.isBlank()) {
            throw new IllegalArgumentException("topicName must not be null or blank");
        }
        if (owningDomain == null || owningDomain.isBlank()) {
            throw new IllegalArgumentException("owningDomain must not be null or blank");
        }
        if (producingService == null || producingService.isBlank()) {
            throw new IllegalArgumentException("producingService must not be null or blank");
        }
        if (partitionCount < 1) {
            throw new IllegalArgumentException("partitionCount must be >= 1");
        }
        if (replicationFactor < 1) {
            throw new IllegalArgumentException("replicationFactor must be >= 1");
        }
        if (minInSyncReplicas < 1) {
            throw new IllegalArgumentException("minInSyncReplicas must be >= 1");
        }
        if (minInSyncReplicas > replicationFactor) {
            throw new IllegalArgumentException("minInSyncReplicas cannot exceed replicationFactor");
        }
    }
}
