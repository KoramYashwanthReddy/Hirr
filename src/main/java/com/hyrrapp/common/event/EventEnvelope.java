package com.hyrrapp.common.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.automation.event.DomainEvent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Canonical Enterprise Event Envelope (Module 15).
 * Adheres to CloudEvents-inspired enterprise contract standards established in Module 04.
 *
 * All domain and integration events across HirrApp microservices and bounded contexts
 * must be transmitted using this envelope to guarantee trace correlation, tenant isolation,
 * schema versioning, and idempotency tracking.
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

    /** Canonical event type identifier (e.g. "job.published", "application.submitted") */
    private String eventType;

    /** Schema version number for contract evolution (initial = 1) */
    @Builder.Default
    private int eventVersion = 1;

    /** Exact UTC timestamp when the business fact occurred */
    @Builder.Default
    private Instant occurredAt = Instant.now();

    /** Originating domain service or subsystem name (e.g. "job-service", "billing-service") */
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

    /**
     * Converts a legacy DomainEvent into a standard canonical EventEnvelope for backwards compatibility.
     */
    public static EventEnvelope<Map<String, Object>> fromDomainEvent(DomainEvent de) {
        if (de == null) return null;
        Long parsedTenantId = null;
        if (de.getTenantId() != null) {
            try {
                parsedTenantId = Long.parseLong(de.getTenantId().replace("company_", "").trim());
            } catch (Exception ignored) {
            }
        }
        Instant occ = (de.getOccurredAt() != null)
                ? de.getOccurredAt().atZone(ZoneOffset.UTC).toInstant()
                : Instant.now();

        String typeStr = de.getEventType() != null
                ? de.getEventType().name().toLowerCase().replace('_', '.')
                : "unknown";

        return EventEnvelope.<Map<String, Object>>builder()
                .eventId(de.getEventId())
                .eventType(typeStr)
                .eventVersion(de.getEventVersion() != null ? de.getEventVersion() : 1)
                .occurredAt(occ)
                .producer("hyrrapp-monolith")
                .correlationId(de.getCorrelationId())
                .causationId(de.getCausationId())
                .tenantId(parsedTenantId)
                .aggregateType(de.getAggregateType())
                .aggregateId(de.getAggregateId() != null ? String.valueOf(de.getAggregateId()) : null)
                .payload(de.getPayload())
                .build();
    }
}
