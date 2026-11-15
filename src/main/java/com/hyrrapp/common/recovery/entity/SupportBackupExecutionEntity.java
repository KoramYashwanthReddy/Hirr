package com.hyrrapp.common.recovery.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_backup_executions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportBackupExecutionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "job_id", nullable = false, unique = true, length = 64)
    private String jobId;

    @Column(name = "policy_id", nullable = false, length = 64)
    private String policyId;

    @Column(name = "data_category", nullable = false, length = 64)
    private String dataCategory;

    @Column(name = "backup_type", nullable = false, length = 64)
    private String backupType;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "artifact_path", length = 500)
    private String artifactPath;

    @Column(name = "artifact_size_bytes")
    private Long artifactSizeBytes;

    @Column(name = "checksum_sha256", length = 64)
    private String checksumSha256;

    @Column(name = "encryption_status", nullable = false, length = 32)
    private String encryptionStatus;

    @Column(name = "verification_status", nullable = false, length = 32)
    private String verificationStatus;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "trigger_source", nullable = false, length = 64)
    private String triggerSource;

    @Column(name = "executed_by", nullable = false, length = 128)
    private String executedBy;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @PrePersist
    public void prePersist() {
        if (startedAt == null) startedAt = OffsetDateTime.now();
        if (status == null) status = "RUNNING";
        if (encryptionStatus == null) encryptionStatus = "ENCRYPTED";
        if (verificationStatus == null) verificationStatus = "PENDING";
        if (triggerSource == null) triggerSource = "SCHEDULED";
        if (executedBy == null) executedBy = "system";
    }
}

