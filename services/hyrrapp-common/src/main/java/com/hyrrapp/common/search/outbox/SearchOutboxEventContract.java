package com.hyrrapp.common.search.outbox;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Canonical CloudEvents-compatible Event Contract for search-relevant business mutations (Module 13).
 * Represents the immutable fact of an authoritative business entity change that must be synchronized
 * into the search index.
 */
@Getter
@Setter
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@ToString
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SearchOutboxEventContract implements Serializable {

    public static final int CURRENT_SCHEMA_VERSION = 1;

    /** Universally unique stable event identifier (UUIDv4) */
    @Builder.Default
    private String eventId = UUID.randomUUID().toString();

    /** Canonical event type identifier (e.g. "hirrapp.search.job.v1") */
    private String eventType;

    /** Contract schema version for evolution control */
    @Builder.Default
    private int schemaVersion = CURRENT_SCHEMA_VERSION;

    /** Aggregate domain entity type (e.g. "JOB", "CANDIDATE", "COMPANY", "DOCUMENT") */
    private String aggregateType;

    /** Identifier of the target aggregate instance */
    private String aggregateId;

    /** Owning tenant/company identifier, where applicable; null for independent candidate profiles */
    private Long tenantId;

    /** The specific lifecycle action performed on the source entity */
    private SearchOutboxAction action;

    /** Authoritative optimistic locking version or mutation revision */
    private Long aggregateVersion;

    /** Timestamp when the business mutation occurred (UTC) */
    @Builder.Default
    private Instant occurredAt = Instant.now();

    /** Distributed correlation identifier propagating from HTTP or context */
    private String correlationId;

    /** Identifier of the triggering command or parent interaction */
    private String causationId;

    /** Compact, minimized reference payload */
    private SearchOutboxPayload payload;

    /** Initial outbox status: strictly PENDING upon creation */
    @Builder.Default
    private SearchOutboxStatus status = SearchOutboxStatus.PENDING;

    /**
     * Validates structural invariants and required fields of the event contract.
     */
    public void validate() {
        Objects.requireNonNull(eventId, "eventId must not be null");
        if (eventId.isBlank()) throw new IllegalArgumentException("eventId must not be blank");
        Objects.requireNonNull(eventType, "eventType must not be null");
        if (eventType.isBlank()) throw new IllegalArgumentException("eventType must not be blank");
        Objects.requireNonNull(aggregateType, "aggregateType must not be null");
        if (aggregateType.isBlank()) throw new IllegalArgumentException("aggregateType must not be blank");
        Objects.requireNonNull(aggregateId, "aggregateId must not be null");
        if (aggregateId.isBlank()) throw new IllegalArgumentException("aggregateId must not be blank");
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        if (schemaVersion < 1) throw new IllegalArgumentException("schemaVersion must be >= 1");
    }
}

