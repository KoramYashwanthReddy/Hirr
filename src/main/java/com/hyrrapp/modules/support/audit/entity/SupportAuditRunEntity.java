package com.hyrrapp.modules.support.audit.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_audit_runs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAuditRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, unique = true, length = 64)
    private String runId;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_status", nullable = false, length = 32)
    @Builder.Default
    private AuditExecutionStatus executionStatus = AuditExecutionStatus.COMPLETED;

    @Column(name = "trigger_type", nullable = false, length = 32)
    @Builder.Default
    private String triggerType = "SYSTEM_BASELINE";

    @Column(name = "triggered_by", nullable = false, length = 150)
    private String triggeredBy;

    @Column(name = "scope", nullable = false, length = 255)
    private String scope;

    @Column(name = "total_components", nullable = false)
    @Builder.Default
    private Integer totalComponents = 0;

    @Column(name = "total_checks", nullable = false)
    @Builder.Default
    private Integer totalChecks = 0;

    @Column(name = "completed_checks", nullable = false)
    @Builder.Default
    private Integer completedChecks = 0;

    @Column(name = "failed_checks", nullable = false)
    @Builder.Default
    private Integer failedChecks = 0;

    @Column(name = "unverified_checks", nullable = false)
    @Builder.Default
    private Integer unverifiedChecks = 0;

    @Column(name = "total_findings", nullable = false)
    @Builder.Default
    private Integer totalFindings = 0;

    @Column(name = "critical_findings", nullable = false)
    @Builder.Default
    private Integer criticalFindings = 0;

    @Column(name = "high_findings", nullable = false)
    @Builder.Default
    private Integer highFindings = 0;

    @Column(name = "medium_findings", nullable = false)
    @Builder.Default
    private Integer mediumFindings = 0;

    @Column(name = "low_findings", nullable = false)
    @Builder.Default
    private Integer lowFindings = 0;

    @Column(name = "informational_findings", nullable = false)
    @Builder.Default
    private Integer informationalFindings = 0;

    @Column(name = "backend_build_status", nullable = false, length = 32)
    @Builder.Default
    private String backendBuildStatus = "VERIFIED_PASS";

    @Column(name = "backend_test_status", nullable = false, length = 32)
    @Builder.Default
    private String backendTestStatus = "VERIFIED_PASS";

    @Column(name = "frontend_validation_status", nullable = false, length = 32)
    @Builder.Default
    private String frontendValidationStatus = "PARTIALLY_VERIFIED";

    @Column(name = "database_verification_status", nullable = false, length = 32)
    @Builder.Default
    private String databaseVerificationStatus = "VERIFIED_PASS";

    @Column(name = "security_verification_status", nullable = false, length = 32)
    @Builder.Default
    private String securityVerificationStatus = "VERIFIED_PASS";

    @Column(name = "infrastructure_status", nullable = false, length = 32)
    @Builder.Default
    private String infrastructureStatus = "PARTIALLY_VERIFIED";

    @Column(name = "summary_notes", columnDefinition = "TEXT")
    private String summaryNotes;

    @Column(name = "started_at", nullable = false)
    @Builder.Default
    private LocalDateTime startedAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

