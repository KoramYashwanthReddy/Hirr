package com.hyrrapp.common.observability.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Enterprise Apache Kafka Platform Observability Metrics (Module 24).
 * Enforces strict bounded label cardinality (governed topic names, consumer groups).
 * Never attaches event payloads, partition offsets, event IDs, or user IDs to metric tags.
 */
@Component
@Slf4j
public class KafkaObservabilityMetrics {

    public static final String METRIC_KAFKA_PRODUCER_PUBLISHED = "hyrrapp.kafka.producer.published.total";
    public static final String METRIC_KAFKA_PRODUCER_DURATION = "hyrrapp.kafka.producer.duration";
    public static final String METRIC_KAFKA_PRODUCER_ERRORS = "hyrrapp.kafka.producer.errors.total";

    public static final String METRIC_KAFKA_CONSUMER_PROCESSED = "hyrrapp.kafka.consumer.processed.total";
    public static final String METRIC_KAFKA_CONSUMER_DURATION = "hyrrapp.kafka.consumer.duration";
    public static final String METRIC_KAFKA_CONSUMER_ERRORS = "hyrrapp.kafka.consumer.errors.total";
    public static final String METRIC_KAFKA_CONSUMER_DLQ = "hyrrapp.kafka.consumer.dlq.total";

    private final MeterRegistry meterRegistry;

    public KafkaObservabilityMetrics() {
        this(new SimpleMeterRegistry());
    }

    public KafkaObservabilityMetrics(@Autowired(required = false) MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    public void recordProducerPublish(String topic, String status, Duration duration) {
        try {
            String safeTopic = sanitize(topic, "unknown_topic");
            String safeStatus = sanitize(status, "success");

            Counter.builder(METRIC_KAFKA_PRODUCER_PUBLISHED)
                    .description("Total messages dispatched to Kafka topics")
                    .tag("topic", safeTopic)
                    .tag("status", safeStatus)
                    .register(meterRegistry)
                    .increment();

            if (duration != null) {
                Timer.builder(METRIC_KAFKA_PRODUCER_DURATION)
                        .description("Latency distribution of Kafka broker publication acks")
                        .tag("topic", safeTopic)
                        .register(meterRegistry)
                        .record(duration);
            }
        } catch (Exception ex) {
            log.trace("Failed to record Kafka producer publish metric: {}", ex.getMessage());
        }
    }

    public void recordProducerError(String topic, String errorType) {
        try {
            Counter.builder(METRIC_KAFKA_PRODUCER_ERRORS)
                    .description("Total Kafka message publish failures")
                    .tag("topic", sanitize(topic, "unknown_topic"))
                    .tag("error_type", sanitize(errorType, "broker_unreachable"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record Kafka producer error metric: {}", ex.getMessage());
        }
    }

    public void recordConsumerProcessed(String consumerName, String topic, String status, Duration duration) {
        try {
            String safeConsumer = sanitize(consumerName, "unknown_consumer");
            String safeTopic = sanitize(topic, "unknown_topic");
            String safeStatus = sanitize(status, "success");

            Counter.builder(METRIC_KAFKA_CONSUMER_PROCESSED)
                    .description("Total messages processed by Kafka consumers")
                    .tag("consumer", safeConsumer)
                    .tag("topic", safeTopic)
                    .tag("status", safeStatus)
                    .register(meterRegistry)
                    .increment();

            if (duration != null) {
                Timer.builder(METRIC_KAFKA_CONSUMER_DURATION)
                        .description("Processing duration distribution for Kafka consumer handlers")
                        .tag("consumer", safeConsumer)
                        .tag("topic", safeTopic)
                        .register(meterRegistry)
                        .record(duration);
            }
        } catch (Exception ex) {
            log.trace("Failed to record Kafka consumer processed metric: {}", ex.getMessage());
        }
    }

    public void recordConsumerError(String consumerName, String topic, String errorType) {
        try {
            Counter.builder(METRIC_KAFKA_CONSUMER_ERRORS)
                    .description("Total Kafka consumer processing failures")
                    .tag("consumer", sanitize(consumerName, "unknown_consumer"))
                    .tag("topic", sanitize(topic, "unknown_topic"))
                    .tag("error_type", sanitize(errorType, "business_handler_exception"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record Kafka consumer error metric: {}", ex.getMessage());
        }
    }

    public void recordConsumerDlq(String consumerName, String topic) {
        try {
            Counter.builder(METRIC_KAFKA_CONSUMER_DLQ)
                    .description("Total consumer messages quarantined to dead letter topics")
                    .tag("consumer", sanitize(consumerName, "unknown_consumer"))
                    .tag("topic", sanitize(topic, "unknown_topic"))
                    .register(meterRegistry)
                    .increment();
        } catch (Exception ex) {
            log.trace("Failed to record Kafka consumer DLQ metric: {}", ex.getMessage());
        }
    }

    private static String sanitize(String input, String fallback) {
        if (input == null || input.isBlank()) return fallback;
        String sanitized = input.trim().toLowerCase().replaceAll("[^a-z0-9_\\-.]", "_");
        return sanitized.length() > 50 ? sanitized.substring(0, 50) : sanitized;
    }
}
