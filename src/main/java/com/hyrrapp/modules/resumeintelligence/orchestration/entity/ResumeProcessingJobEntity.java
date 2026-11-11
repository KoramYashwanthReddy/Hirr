package com.hyrrapp.modules.resumeintelligence.orchestration.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.FailureCategory;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "resume_processing_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeProcessingJobEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_key", nullable = false, unique = true, length = 64)
    private String jobKey;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_version_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeVersion resumeVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserDocument document;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User candidate;

    @Column(name = "workflow_type", nullable = false, length = 50)
    @Builder.Default
    private String workflowType = "STANDARD_PIPELINE";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private ProcessingJobStatus status = ProcessingJobStatus.QUEUED;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_stage", length = 50)
    private ProcessingStageType currentStage;

    @Column(name = "progress_percentage", nullable = false)
    @Builder.Default
    private int progressPercentage = 0;

    @Column(name = "total_stages_count", nullable = false)
    @Builder.Default
    private int totalStagesCount = 12;

    @Column(name = "completed_stages_count", nullable = false)
    @Builder.Default
    private int completedStagesCount = 0;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private int retryCount = 0;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private int maxRetries = 3;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_error_category", length = 50)
    private FailureCategory lastErrorCategory;

    @Column(name = "last_error_message", length = 1000)
    private String lastErrorMessage;

    @Column(name = "lease_worker_id", length = 100)
    private String leaseWorkerId;

    @Column(name = "lease_expires_at")
    private LocalDateTime leaseExpiresAt;

    @Column(name = "is_cancelled", nullable = false)
    @Builder.Default
    private boolean isCancelled = false;

    @Column(name = "credit_operation_reference", length = 64)
    private String creditOperationReference;

    @Column(name = "billing_mode", length = 40)
    @Builder.Default
    private String billingMode = "INCLUDED_SUBSCRIPTION_QUOTA";

    @Column(name = "credit_reservation_reference", length = 64)
    private String creditReservationReference;

    @Column(name = "credit_consumption_tx_ref", length = 64)
    private String creditConsumptionTxRef;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("sequenceOrder ASC")
    @Builder.Default
    private List<ResumeProcessingStageEntity> stages = new ArrayList<>();

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("executedAt DESC")
    @Builder.Default
    private List<ResumeProcessingAttemptEntity> attempts = new ArrayList<>();

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public String getCorrelationId() {
        return this.correlationId != null && !this.correlationId.isBlank() ? this.correlationId : this.jobKey;
    }
}

