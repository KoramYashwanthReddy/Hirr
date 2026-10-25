package com.hyrrapp.modules.automation.service;

import java.time.Instant;

/**
 * Encapsulates the broker acknowledgement returned upon successful Kafka dispatch.
 */
public record KafkaPublishResult(
        String topic,
        int partition,
        long offset,
        boolean acknowledged,
        Instant timestamp
) {}
