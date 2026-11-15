package com.hyrrapp.common.processing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_processing_dead_letter")
public class ProcessingDeadLetterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "dlq_id", nullable = false, unique = true, length = 64)
    private String dlqId;

    @Column(name = "entity_type", nullable = false, length = 32)
    private String entityType; // JOB, EVENT

    @Column(name = "entity_id", nullable = false, length = 64)
    private String entityId;

    @Column(name = "failure_category", nullable = false, length = 64)
    private String failureCategory;

    @Column(name = "failure_reason", nullable = false, columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "sanitized_stack_summary", columnDefinition = "TEXT")
    private String sanitizedStackSummary;

    @Column(name = "original_payload_json", nullable = false, columnDefinition = "TEXT")
    private String originalPayloadJson;

    @Column(name = "replay_status", nullable = false, length = 32)
    @Builder.Default
    private String replayStatus = "PENDING"; // PENDING, REPLAYED, DISCARDED

    @Column(name = "replayed_by", length = 128)
    private String replayedBy;

    @Column(name = "replayed_at")
    private Instant replayedAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

