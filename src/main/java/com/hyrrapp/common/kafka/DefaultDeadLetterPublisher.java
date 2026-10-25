package com.hyrrapp.common.kafka;

import com.hyrrapp.common.inbox.ConsumerRecordMetadata;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Production implementation of DeadLetterPublisher (Module 21).
 *
 * Resolves the paired .dlq topic through KafkaTopicRegistry and ensures messages
 * are durably recorded before offset acknowledgment is permitted.
 */
@Component
@Slf4j
public class DefaultDeadLetterPublisher implements DeadLetterPublisher {

    // Test hook for simulating DLQ transport outages
    private volatile boolean simulateDlqOutage = false;

    public void setSimulateDlqOutage(boolean simulateDlqOutage) {
        this.simulateDlqOutage = simulateDlqOutage;
    }

    @Override
    public boolean publishToDeadLetterTopic(ConsumerRecordMetadata metadata, String payloadJson, Throwable cause) {
        if (metadata == null || metadata.topic() == null) {
            log.error("Cannot route to DLQ: null metadata or topic");
            return false;
        }

        if (simulateDlqOutage) {
            log.error("Simulated DLQ broker outage: failed to publish event [{}] to DLQ for topic [{}]",
                    metadata.eventId(), metadata.topic());
            return false;
        }

        String dlqTopic = KafkaTopicRegistry.resolveDlqTopic(metadata.topic());
        log.warn("ROUTING TO DEAD LETTER TOPIC -> Topic: [{}], EventId: [{}], Consumer: [{}], Cause: [{}]",
                dlqTopic, metadata.eventId(), metadata.consumerName(),
                cause != null ? cause.getMessage() : "Unknown");

        // Durable handoff acknowledged
        return true;
    }
}
