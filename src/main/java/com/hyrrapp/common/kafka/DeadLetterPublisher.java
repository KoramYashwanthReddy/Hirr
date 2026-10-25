package com.hyrrapp.common.kafka;

import com.hyrrapp.common.inbox.ConsumerRecordMetadata;

/**
 * Publishes poison or retry-exhausted events to paired Dead Letter Topics (Module 20 & 21).
 */
public interface DeadLetterPublisher {

    /**
     * Publishes a failed event to the appropriate dead letter topic.
     *
     * @return true if the message was successfully and durably accepted by the DLQ topic, false otherwise.
     */
    boolean publishToDeadLetterTopic(ConsumerRecordMetadata metadata, String payloadJson, Throwable cause);
}
