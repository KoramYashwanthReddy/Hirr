package com.hyrrapp.common.kafka;

import java.util.Map;

/**
 * Resolved specification plan for provisioning or reconciling a governed Kafka topic.
 */
public record TopicProvisioningPlan(
        String topicName,
        int partitions,
        int replicationFactor,
        Map<String, String> topicConfigs
) {}
