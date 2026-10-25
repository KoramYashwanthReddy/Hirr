package com.hyrrapp.modules.automation.service;

/**
 * Thrown when an outbox event type cannot be resolved to an authoritative Kafka topic contract.
 * Classifies as a permanent, non-retryable configuration failure.
 */
public class UnmappedEventTopicException extends RuntimeException {

    private final String eventType;

    public UnmappedEventTopicException(String eventType) {
        super("No authoritative Kafka topic mapping registered for event type: " + eventType);
        this.eventType = eventType;
    }

    public String getEventType() {
        return eventType;
    }
}
