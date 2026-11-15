package com.hyrrapp.common.operations.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_ops_runbooks")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsRunbookEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "runbook_id", nullable = false, unique = true, length = 64)
    private String runbookId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "category", nullable = false, length = 64)
    private String category; // APP_STARTUP, AUTH_OUTAGE, DATABASE_FAILURE, HIGH_ERROR_RATE, LATENCY_DEGRADATION, JOB_BACKLOG, RECOVERY_DISASTER, SECURITY_BREACH, SSO_OUTAGE

    @Column(name = "severity", nullable = false, length = 32)
    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    @Column(name = "current_version", nullable = false)
    private Integer currentVersion;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // DRAFT, IN_REVIEW, APPROVED, ACTIVE, DEPRECATED, ARCHIVED

    @Column(name = "symptoms", nullable = false, columnDefinition = "TEXT")
    private String symptoms;

    @Column(name = "diagnostic_steps", nullable = false, columnDefinition = "TEXT")
    private String diagnosticSteps;

    @Column(name = "remediation_steps", nullable = false, columnDefinition = "TEXT")
    private String remediationSteps;

    @Column(name = "rollback_steps", nullable = false, columnDefinition = "TEXT")
    private String rollbackSteps;

    @Column(name = "verification_steps", nullable = false, columnDefinition = "TEXT")
    private String verificationSteps;

    @Column(name = "escalation_criteria", nullable = false, columnDefinition = "TEXT")
    private String escalationCriteria;

    @Column(name = "owner_role", nullable = false, length = 64)
    private String ownerRole;

    @Column(name = "author_email", nullable = false, length = 255)
    private String authorEmail;

    @Column(name = "approved_by", length = 255)
    private String approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "related_alert_rule", length = 128)
    private String relatedAlertRule;

    @Column(name = "related_incident_category", length = 64)
    private String relatedIncidentCategory;

    @Column(name = "last_exercised_at")
    private Instant lastExercisedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (currentVersion == null) currentVersion = 1;
        if (status == null) status = "ACTIVE";
        if (severity == null) severity = "HIGH";
        if (ownerRole == null) ownerRole = "ROLE_SUPPORT_LEAD";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }
}

