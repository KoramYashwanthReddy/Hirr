package com.hyrrapp.common.search.kafka;

import java.util.Objects;

/**
 * Deterministic Kafka partition key builder for Hirr Unified Search Platform (HUSP).
 * <p>
 * Ensures strict per-aggregate ordering on Kafka partitions while distributing
 * workload evenly across available partitions to prevent tenant hotspots.
 */
public final class HuspKafkaKeyBuilder {

    private HuspKafkaKeyBuilder() {
        // utility class
    }

    /**
     * Builds a composite deterministic partition key.
     * <p>
     * Format: {@code <tenantId>:<aggregateId>}
     *
     * @param tenantId    tenant identifier (must not be blank)
     * @param aggregateId aggregate identifier (must not be blank)
     * @return composite partition key
     */
    public static String buildPartitionKey(String tenantId, String aggregateId) {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId cannot be null or blank for Kafka partition key");
        }
        if (aggregateId == null || aggregateId.isBlank()) {
            throw new IllegalArgumentException("aggregateId cannot be null or blank for Kafka partition key");
        }
        return tenantId.trim() + ":" + aggregateId.trim();
    }

    /**
     * Extracts the tenantId from a composite partition key.
     */
    public static String extractTenantId(String partitionKey) {
        Objects.requireNonNull(partitionKey, "partitionKey cannot be null");
        int delimiterIdx = partitionKey.indexOf(':');
        if (delimiterIdx <= 0 || delimiterIdx >= partitionKey.length() - 1) {
            throw new IllegalArgumentException("Invalid composite partition key format: " + partitionKey);
        }
        String tenant = partitionKey.substring(0, delimiterIdx).trim();
        if (tenant.isEmpty()) {
            throw new IllegalArgumentException("Tenant ID cannot be empty in partition key: " + partitionKey);
        }
        return tenant;
    }

    /**
     * Extracts the aggregateId from a composite partition key.
     */
    public static String extractAggregateId(String partitionKey) {
        Objects.requireNonNull(partitionKey, "partitionKey cannot be null");
        int delimiterIdx = partitionKey.indexOf(':');
        if (delimiterIdx <= 0 || delimiterIdx >= partitionKey.length() - 1) {
            throw new IllegalArgumentException("Invalid composite partition key format: " + partitionKey);
        }
        String aggregate = partitionKey.substring(delimiterIdx + 1).trim();
        if (aggregate.isEmpty()) {
            throw new IllegalArgumentException("Aggregate ID cannot be empty in partition key: " + partitionKey);
        }
        return aggregate;
    }
}

