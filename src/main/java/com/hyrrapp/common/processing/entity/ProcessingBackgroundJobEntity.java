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
@Table(name = "app_processing_background_jobs")
public class ProcessingBackgroundJobEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false, unique = true, length = 64)
    private String jobId;

    @Column(name = "job_type", nullable = false, length = 100)
    private String jobType;

    @Column(name = "business_operation_id", length = 64)
    private String businessOperationId;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "priority", nullable = false)
    @Builder.Default
    private Integer priority = 5;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "QUEUED"; // QUEUED, CLAIMED, RUNNING, RETRY_WAIT, SUCCEEDED, FAILED_PERMANENTLY, DEAD_LETTERED, CANCELLED

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 5;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "claimed_by", length = 128)
    private String claimedBy;

    @Column(name = "claim_token", length = 64)
    private String claimToken;

    @Column(name = "lease_expires_at")
    private Instant leaseExpiresAt;

    @Column(name = "payload_json", nullable = false, columnDefinition = "TEXT")
    private String payloadJson;

    @Column(name = "payload_checksum", nullable = false, length = 64)
    private String payloadChecksum;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "last_error_category", length = 64)
    private String lastErrorCategory;

    @Column(name = "safe_error_summary", length = 500)
    private String safeErrorSummary;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;
}

