package com.hyrrapp.modules.jobs.entity;

import com.hyrrapp.modules.jobs.enums.ErrorCategory;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "background_job_executions",
        indexes = {
                @Index(name = "idx_bg_exec_job_attempt", columnList = "job_id, attempt_number"),
                @Index(name = "idx_bg_exec_created", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackgroundJobExecutionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false, length = 128)
    private String jobId;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber;

    @Column(name = "worker_id", length = 128)
    private String workerId;

    @Column(name = "fencing_token")
    private Long fencingToken;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private JobStatus status;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "error_category", length = 100)
    private ErrorCategory errorCategory;

    @Column(name = "error_details", length = 1000)
    private String errorDetails;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.startedAt == null) {
            this.startedAt = LocalDateTime.now();
        }
    }
}
