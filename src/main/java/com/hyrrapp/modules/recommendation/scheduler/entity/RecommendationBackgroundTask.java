package com.hyrrapp.modules.recommendation.scheduler.entity;

import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskFailureCategory;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskStatus;
import com.hyrrapp.modules.recommendation.scheduler.enums.RecommendationTaskType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Enterprise durable background task entity for asynchronous recommendation execution,
 * scheduling, retry backoff, and distributed lease claiming.
 */
@Entity
@Table(
        name = "recommendation_background_tasks",
        indexes = {
                @Index(name = "idx_rec_task_id", columnList = "task_id", unique = true),
                @Index(name = "idx_rec_task_status_sched", columnList = "status, scheduled_at"),
                @Index(name = "idx_rec_task_status_lease", columnList = "status, lease_expires_at"),
                @Index(name = "idx_rec_task_user", columnList = "user_id"),
                @Index(name = "idx_rec_task_company", columnList = "company_id"),
                @Index(name = "idx_rec_task_idemp", columnList = "idempotency_key", unique = true),
                @Index(name = "idx_rec_task_type_status", columnList = "task_type, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationBackgroundTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false, unique = true, length = 64)
    private String taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", nullable = false, length = 64)
    private RecommendationTaskType taskType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private RecommendationTaskStatus status = RecommendationTaskStatus.QUEUED;

    @Column(name = "priority", nullable = false)
    @Builder.Default
    private int priority = 5;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "reference_id", length = 100)
    private String referenceId;

    @Column(name = "payload_json", columnDefinition = "TEXT")
    private String payloadJson;

    @Column(name = "idempotency_key", length = 255, unique = true)
    private String idempotencyKey;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "source_data_version")
    @Builder.Default
    private Long sourceDataVersion = 1L;

    @Column(name = "attempts", nullable = false)
    @Builder.Default
    private int attempts = 0;

    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private int maxAttempts = 3;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "lease_token", length = 64)
    private String leaseToken;

    @Column(name = "lease_expires_at")
    private LocalDateTime leaseExpiresAt;

    @Column(name = "claimed_by", length = 100)
    private String claimedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_category", length = 50)
    private RecommendationTaskFailureCategory failureCategory;

    @Column(name = "failure_message", columnDefinition = "TEXT")
    private String failureMessage;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.scheduledAt == null) {
            this.scheduledAt = now;
        }
        if (this.status == null) {
            this.status = RecommendationTaskStatus.QUEUED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
