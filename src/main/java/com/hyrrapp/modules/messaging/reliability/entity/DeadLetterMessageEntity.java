package com.hyrrapp.modules.messaging.reliability.entity;

import com.hyrrapp.modules.messaging.reliability.enums.DeadLetterStatus;
import com.hyrrapp.modules.messaging.reliability.enums.FailureCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "dead_letter_messages", indexes = {
        @Index(name = "idx_dlq_status_cat", columnList = "status, failure_category"),
        @Index(name = "idx_dlq_type_consumer", columnList = "event_type, consumer_name"),
        @Index(name = "idx_dlq_tenant_time", columnList = "tenant_id, quarantined_at"),
        @Index(name = "idx_dlq_event_id", columnList = "event_id"),
        @Index(name = "idx_dlq_correlation_id", columnList = "correlation_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeadLetterMessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dlq_id", nullable = false, unique = true, length = 64)
    private String dlqId;

    @Column(name = "event_id", nullable = false)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "event_version", nullable = false)
    @Builder.Default
    private Integer eventVersion = 1;

    @Column(name = "producer", nullable = false, length = 100)
    private String producer;

    @Column(name = "consumer_name", nullable = false, length = 150)
    private String consumerName;

    @Column(name = "destination", length = 200)
    private String destination;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", nullable = false, length = 64)
    private FailureCategory failureCategory;

    @Column(name = "failure_reason", nullable = false, columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "error_details", columnDefinition = "TEXT")
    private String errorDetails;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 1;

    @Column(name = "payload_preview", columnDefinition = "TEXT")
    private String payloadPreview;

    @Column(name = "payload_reference")
    private String payloadReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private DeadLetterStatus status = DeadLetterStatus.DEAD_LETTERED;

    @Column(name = "tenant_id", length = 128)
    private String tenantId;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "trace_id", length = 64)
    private String traceId;

    @Column(name = "replay_count", nullable = false)
    @Builder.Default
    private Integer replayCount = 0;

    @Column(name = "last_replayed_at")
    private LocalDateTime lastReplayedAt;

    @Column(name = "last_replayed_by", length = 100)
    private String lastReplayedBy;

    @Column(name = "quarantined_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime quarantinedAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}

