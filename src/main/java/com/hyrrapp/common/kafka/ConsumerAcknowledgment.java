package com.hyrrapp.common.kafka;

/**
 * Contract for explicit, manual offset acknowledgment in consumer listeners (Module 21).
 *
 * Decouples consumer reliability and acknowledgment semantics from specific broker client
 * libraries, allowing seamless adaptation to Spring Kafka Acknowledgment (ack::acknowledge),
 * native KafkaConsumer (commitSync), or test harnesses.
 */
@FunctionalInterface
public interface ConsumerAcknowledgment {

    /**
     * Acknowledges that the message has reached its required durable outcome
     * (database-local transaction commit or verified dead-letter handoff).
     */
    void acknowledge();
}
