package com.hyrrapp.modules.integration.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "integration_audit_runs",
        indexes = {
                @Index(name = "idx_integ_audit_runs_created", columnList = "created_at"),
                @Index(name = "idx_integ_audit_runs_actor", columnList = "executed_by")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntegrationAuditRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "executed_by", nullable = false, length = 100)
    private String executedBy;

    @Column(name = "actor_role", nullable = false, length = 50)
    private String actorRole;

    @Column(name = "scope_filter", length = 30)
    private String scopeFilter;

    @Column(name = "readiness_score", nullable = false)
    private Integer readinessScore;

    @Column(name = "total_findings", nullable = false)
    private Integer totalFindings;

    @Column(name = "critical_findings", nullable = false)
    private Integer criticalFindings;

    @Column(name = "execution_duration_ms", nullable = false)
    private Long executionDurationMs;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
