package com.hyrrapp.jobs.outbox;

import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.common.search.outbox.SearchOutboxStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Durable PostgreSQL entity representing a search outbox record in hyrrapp-jobs-service (Module 13).
 * Persisted atomically within the same database transaction as authoritative JobPosting mutations.
 */
@Entity
@Table(
        name = "job_search_outbox_events",
        indexes = {
                @Index(name = "idx_job_outbox_status_created", columnList = "status, created_at"),
                @Index(name = "idx_job_outbox_tenant_agg", columnList = "tenant_id, aggregate_id"),
                @Index(name = "idx_job_outbox_event_id", columnList = "event_id", unique = true)
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobSearchOutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Builder.Default
    @Column(name = "schema_version", nullable = false)
    private int schemaVersion = 1;

    @Column(name = "aggregate_type", nullable = false, length = 50)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false)
    private Long aggregateId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 50)
    private SearchOutboxAction action;

    @Column(name = "aggregate_version")
    private Long aggregateVersion;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "causation_id", length = 128)
    private String causationId;

    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private SearchOutboxStatus status = SearchOutboxStatus.PENDING;

    @Builder.Default
    @Column(name = "retry_count", nullable = false)
    private int retryCount = 0;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (occurredAt == null) {
            occurredAt = now;
        }
        if (status == null) {
            status = SearchOutboxStatus.PENDING;
        }
        if (schemaVersion < 1) {
            schemaVersion = 1;
        }
    }
}

