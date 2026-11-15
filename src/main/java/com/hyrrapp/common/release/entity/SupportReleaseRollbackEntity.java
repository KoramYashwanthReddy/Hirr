package com.hyrrapp.common.release.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_release_rollbacks")
public class SupportReleaseRollbackEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rollback_id", nullable = false, unique = true, length = 64)
    private String rollbackId;

    @Column(name = "source_release_id", nullable = false, length = 64)
    private String sourceReleaseId;

    @Column(name = "target_release_id", nullable = false, length = 64)
    private String targetReleaseId;

    @Column(name = "target_environment", nullable = false, length = 64)
    private String targetEnvironment;

    @Column(name = "rollback_reason", nullable = false, length = 500)
    private String rollbackReason;

    @Column(name = "eligibility_status", nullable = false, length = 64)
    private String eligibilityStatus; // ELIGIBLE, BLOCKED_DB_INCOMPATIBLE, REQUIRES_MANUAL_REVIEW

    @Column(name = "execution_status", nullable = false, length = 32)
    private String executionStatus; // INITIATED, IN_PROGRESS, COMPLETED, FAILED

    @Column(name = "authorized_by", nullable = false, length = 128)
    private String authorizedBy;

    @Column(name = "two_person_authorizer", length = 128)
    private String twoPersonAuthorizer;

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "health_post_rollback", nullable = false, length = 32)
    private String healthPostRollback; // HEALTHY, DEGRADED, FAILED

    @Column(name = "executed_at", nullable = false)
    private OffsetDateTime executedAt;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @PrePersist
    public void prePersist() {
        if (executedAt == null) executedAt = OffsetDateTime.now();
        if (eligibilityStatus == null) eligibilityStatus = "ELIGIBLE";
        if (executionStatus == null) executionStatus = "COMPLETED";
        if (healthPostRollback == null) healthPostRollback = "HEALTHY";
        if (durationMs == null) durationMs = 0L;
    }
}

