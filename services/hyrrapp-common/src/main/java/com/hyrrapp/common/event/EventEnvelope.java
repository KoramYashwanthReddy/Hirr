package com.hyrrapp.common.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Canonical CloudEvents-inspired enterprise event envelope (Module 04).
 *
 * All asynchronous domain events and integration messages across HirrApp
 * microservices adhere to this contract to guarantee distributed correlation,
 * schema versioning, tenant isolation, and idempotent consumption.
 */
@Getter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EventEnvelope<T> {

    /** Universally unique message identifier for deduplication (UUIDv4) */
    @Builder.Default
    private String eventId = UUID.randomUUID().toString();

    /** Canonical event type identifier (e.g. "job.published", "billing.invoice.paid") */
    private String eventType;

    /** Schema version number for contract evolution (initial = 1) */
    @Builder.Default
    private int eventVersion = 1;

    /** Exact UTC timestamp when the domain event occurred */
    @Builder.Default
    private Instant occurredAt = Instant.now();

    /** Originating domain service or subsystem name (e.g. "hyrrapp-billing-service", "hyrrapp-jobs") */
    private String producer;

    /** Distributed correlation identifier propagating from HTTP/W3C trace context */
    private String correlationId;

    /** Identifier of the triggering command or parent event */
    private String causationId;

    /** W3C traceparent or distributed trace identifier */
    private String traceId;

    /** Tenant tenancy identifier (Company ID), null if platform-global */
    private Long tenantId;

    /** Aggregate domain entity type (e.g. "Job", "Application", "Subscription") */
    private String aggregateType;

    /** Identifier of the target aggregate instance */
    private String aggregateId;

    /** Strongly typed or mapped event payload */
    private T payload;

    /** Extensible metadata headers */
    @Builder.Default
    private Map<String, String> metadata = new HashMap<>();

    public Map<String, String> getMetadata() {
        return metadata != null ? Collections.unmodifiableMap(metadata) : Collections.emptyMap();
    }

    public static <T> EventEnvelope<T> of(String eventType, String producer, T payload) {
        return EventEnvelope.<T>builder()
                .eventType(eventType)
                .producer(producer)
                .payload(payload)
                .build();
    }
}
