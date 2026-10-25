package com.hyrrapp.modules.automation.service;

import java.time.Duration;

/**
 * Transport contract for publishing outbox messages to Kafka and awaiting broker acknowledgements.
 */
public interface OutboxKafkaPublisher {

    /**
     * Dispatches an outbox message to Kafka and blocks until the broker configured acknowledgement is confirmed
     * or the timeout expires.
     *
     * @param message the prepared outbox message
     * @param timeout bounded timeout for broker confirmation
     * @return publish result containing topic, partition, and offset
     * @throws RuntimeException on broker failure, timeout, or network interruption
     */
    KafkaPublishResult publish(OutboxKafkaMessage message, Duration timeout);
}
