package com.hyrrapp.common.inbox;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Low-cardinality Micrometer metrics for Consumer Inbox operations (Module 21).
 */
@Component
@Slf4j
public class ConsumerInboxMetrics {

    private final MeterRegistry meterRegistry;

    public ConsumerInboxMetrics(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.meterRegistry = meterRegistryProvider != null ? meterRegistryProvider.getIfAvailable() : null;
    }

    public void recordReceived(String consumerName, String eventType) {
        increment("hyrrapp.inbox.received.total", Tags.of("consumer", safeTag(consumerName), "event_type", safeTag(eventType)));
    }

    public void recordProcessed(String consumerName, String eventType) {
        increment("hyrrapp.inbox.processed.total", Tags.of("consumer", safeTag(consumerName), "event_type", safeTag(eventType)));
    }

    public void recordDuplicate(String consumerName, String outcome) {
        increment("hyrrapp.inbox.duplicate.total", Tags.of("consumer", safeTag(consumerName), "outcome", safeTag(outcome)));
    }

    public void recordOrderingViolation(String consumerName, String violationType) {
        increment("hyrrapp.inbox.ordering.violation.total", Tags.of("consumer", safeTag(consumerName), "violation", safeTag(violationType)));
    }

    public void recordFailure(String consumerName, String failureType) {
        increment("hyrrapp.inbox.failure.total", Tags.of("consumer", safeTag(consumerName), "type", safeTag(failureType)));
    }

    public void recordDlqHandoff(String consumerName, String topic) {
        increment("hyrrapp.inbox.dlq.total", Tags.of("consumer", safeTag(consumerName), "topic", safeTag(topic)));
    }

    private void increment(String metricName, Tags tags) {
        if (meterRegistry != null) {
            try {
                meterRegistry.counter(metricName, tags).increment();
            } catch (Exception ex) {
                log.debug("Failed to record metric [{}]: {}", metricName, ex.getMessage());
            }
        }
    }

    private String safeTag(String tagValue) {
        return tagValue != null && !tagValue.isBlank() ? tagValue : "unknown";
    }
}
