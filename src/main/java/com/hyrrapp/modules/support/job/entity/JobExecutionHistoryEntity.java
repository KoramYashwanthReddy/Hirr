package com.hyrrapp.modules.support.job.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_job_execution_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobExecutionHistoryEntity {

    @Id
    @Column(name = "history_id", length = 64)
    private String historyId;

    @Column(name = "job_id", length = 64, nullable = false)
    private String jobId;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber;

    @Column(name = "worker_id", length = 100, nullable = false)
    private String workerId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "outcome", length = 32, nullable = false)
    private String outcome; // SUCCEEDED, RETRYABLE_FAILURE, TERMINAL_FAILURE, LEASE_EXPIRED

    @Column(name = "error_category", length = 64)
    private String errorCategory;

    @Column(name = "safe_error_summary", length = 500)
    private String safeErrorSummary;

    @Column(name = "execution_duration_ms")
    private Long executionDurationMs;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
    }
}

