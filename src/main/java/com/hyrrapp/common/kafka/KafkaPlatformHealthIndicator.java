package com.hyrrapp.common.kafka;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * HealthIndicator providing operational health and topic governance status for the Kafka platform (Module 20).
 */
@Component("kafkaPlatformHealthIndicator")
@RequiredArgsConstructor
public class KafkaPlatformHealthIndicator implements HealthIndicator {

    private final KafkaPlatformProperties properties;
    private final KafkaTopicRegistry topicRegistry;

    @Override
    public Health health() {
        int registeredTopics = topicRegistry.getAllTopicNames().size();
        Health.Builder builder = Health.up()
                .withDetail("platform", "Apache Kafka Enterprise Platform (Module 20)")
                .withDetail("bootstrapServers", properties.getBootstrapServers())
                .withDetail("securityProtocol", properties.getSecurityProtocol())
                .withDetail("producerAcks", properties.getProducerAcks())
                .withDetail("producerIdempotence", properties.isProducerIdempotence())
                .withDetail("consumerAutoCommit", properties.isConsumerEnableAutoCommit())
                .withDetail("governedTopicsCount", registeredTopics)
                .withDetail("topicNamingStandard", "hyrrapp.<domain>.<purpose>.v<ver>[.(retry|dlq)]");

        return builder.build();
    }
}
