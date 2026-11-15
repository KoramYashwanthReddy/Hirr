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
@Table(name = "support_release_deployments")
public class SupportReleaseDeploymentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "deployment_id", nullable = false, unique = true, length = 64)
    private String deploymentId;

    @Column(name = "release_id", nullable = false, length = 64)
    private String releaseId;

    @Column(name = "target_environment", nullable = false, length = 64)
    private String targetEnvironment;

    @Column(name = "strategy", nullable = false, length = 64)
    private String strategy; // ROLLING, BLUE_GREEN, CANARY, SINGLE_INSTANCE

    @Column(name = "status", nullable = false, length = 32)
    private String status; // QUEUED, DEPLOYING, VERIFYING, SUCCEEDED, FAILED, ROLLBACK_TRIGGERED

    @Column(name = "health_check_status", nullable = false, length = 32)
    private String healthCheckStatus; // HEALTHY, DEGRADED, FAILED

    @Column(name = "smoke_test_status", nullable = false, length = 32)
    private String smokeTestStatus; // PASSED, FAILED, SKIPPED

    @Column(name = "duration_ms", nullable = false)
    private Long durationMs;

    @Column(name = "deployed_by", nullable = false, length = 128)
    private String deployedBy;

    @Column(name = "started_at", nullable = false)
    private OffsetDateTime startedAt;

    @Column(name = "completed_at", nullable = false)
    private OffsetDateTime completedAt;

    @Column(name = "execution_logs", columnDefinition = "TEXT")
    private String executionLogs;

    @PrePersist
    public void prePersist() {
        if (startedAt == null) startedAt = OffsetDateTime.now();
        if (completedAt == null) completedAt = OffsetDateTime.now();
        if (strategy == null) strategy = "ROLLING";
        if (status == null) status = "SUCCEEDED";
        if (healthCheckStatus == null) healthCheckStatus = "HEALTHY";
        if (smokeTestStatus == null) smokeTestStatus = "PASSED";
        if (durationMs == null) durationMs = 0L;
        if (deployedBy == null) deployedBy = "sre-runner";
    }
}

