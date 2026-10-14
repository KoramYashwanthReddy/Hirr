package com.hyrrapp.modules.integration.sync.entity;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.sync.model.SynchronizationRunStatus;
import com.hyrrapp.modules.integration.sync.model.SynchronizationTriggerType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "integration_sync_runs", indexes = {
        @Index(name = "idx_sync_run_instance_created", columnList = "instance_id, created_at"),
        @Index(name = "idx_sync_run_status_created", columnList = "status, created_at"),
        @Index(name = "idx_sync_run_retry", columnList = "status, next_retry_at"),
        @Index(name = "idx_sync_run_correlation", columnList = "correlation_id")
}, uniqueConstraints = @UniqueConstraint(name = "uk_sync_run_active_key", columnNames = "active_key"))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class SynchronizationRun {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "instance_id", nullable = false)
    private Long instanceId;
    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;
    @Enumerated(EnumType.STRING) @Column(name = "scope", nullable = false, length = 30)
    private IntegrationScope scope;
    @Column(name = "company_id") private Long companyId;
    @Column(name = "user_id") private Long userId;
    @Column(name = "operation", nullable = false, length = 64) private String operation;
    @Enumerated(EnumType.STRING) @Column(name = "trigger_type", nullable = false, length = 20)
    private SynchronizationTriggerType triggerType;
    @Enumerated(EnumType.STRING) @Column(name = "status", nullable = false, length = 30)
    private SynchronizationRunStatus status;
    @Column(name = "started_at") private LocalDateTime startedAt;
    @Column(name = "last_progress_at") private LocalDateTime lastProgressAt;
    @Column(name = "completed_at") private LocalDateTime completedAt;
    @Column(name = "pages_processed", nullable = false) @Builder.Default private int pagesProcessed = 0;
    @Column(name = "records_discovered", nullable = false) @Builder.Default private long recordsDiscovered = 0;
    @Column(name = "records_processed", nullable = false) @Builder.Default private long recordsProcessed = 0;
    @Column(name = "records_imported", nullable = false) @Builder.Default private long recordsImported = 0;
    @Column(name = "records_updated", nullable = false) @Builder.Default private long recordsUpdated = 0;
    @Column(name = "records_skipped", nullable = false) @Builder.Default private long recordsSkipped = 0;
    @Column(name = "records_duplicates", nullable = false) @Builder.Default private long recordsDuplicates = 0;
    @Column(name = "records_conflicts", nullable = false) @Builder.Default private long recordsConflicts = 0;
    @Column(name = "records_failed", nullable = false) @Builder.Default private long recordsFailed = 0;
    @Column(name = "retry_count", nullable = false) @Builder.Default private int retryCount = 0;
    @Column(name = "next_retry_at") private LocalDateTime nextRetryAt;
    @Column(name = "error_code", length = 80) private String errorCode;
    @Column(name = "error_summary", length = 500) private String errorSummary;
    @Column(name = "initiated_by", nullable = false, length = 100) private String initiatedBy;
    @Column(name = "correlation_id", nullable = false, length = 64) private String correlationId;
    @Column(name = "active_key", length = 180) private String activeKey;
    @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
    @Version @Column(name = "version") private Long version;

    @PrePersist void createTimestamps() { LocalDateTime now = LocalDateTime.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void updateTimestamp() { updatedAt = LocalDateTime.now(); }
}
