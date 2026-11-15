package com.hyrrapp.modules.support.technical.reproduction.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_engineering_handoffs",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_seh_handoff_id", columnNames = {"handoff_id"})
        },
        indexes = {
                @Index(name = "idx_seh_handoff_id", columnList = "handoff_id"),
                @Index(name = "idx_seh_case_id", columnList = "case_id"),
                @Index(name = "idx_seh_report_id", columnList = "report_id"),
                @Index(name = "idx_seh_team", columnList = "target_engineering_team"),
                @Index(name = "idx_seh_status", columnList = "status"),
                @Index(name = "idx_seh_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportEngineeringHandoffEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "handoff_id", nullable = false, unique = true, length = 64)
    private String handoffId;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "report_id", length = 64)
    private String reportId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "problem_summary", nullable = false, columnDefinition = "TEXT")
    private String problemSummary;

    @Column(name = "user_business_impact", nullable = false, columnDefinition = "TEXT")
    private String userBusinessImpact;

    @Column(name = "observed_behavior", nullable = false, columnDefinition = "TEXT")
    private String observedBehavior;

    @Column(name = "expected_behavior", nullable = false, columnDefinition = "TEXT")
    private String expectedBehavior;

    @Column(name = "reproduction_status", nullable = false, length = 64)
    @Builder.Default
    private String reproductionStatus = "NOT_ATTEMPTED";

    @Column(name = "reproduction_instructions", columnDefinition = "TEXT")
    private String reproductionInstructions;

    @Column(name = "app_version", length = 64)
    private String appVersion;

    @Column(name = "environment", nullable = false, length = 64)
    @Builder.Default
    private String environment = "PRODUCTION";

    @Column(name = "suspected_component", length = 128)
    private String suspectedComponent;

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM";

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "P3";

    @Column(name = "target_engineering_team", nullable = false, length = 128)
    private String targetEngineeringTeam;

    @Column(name = "target_assignee_id", length = 128)
    private String targetAssigneeId;

    @Column(name = "target_assignee_name", length = 128)
    private String targetAssigneeName;

    @Column(name = "creator_id", nullable = false, length = 128)
    private String creatorId;

    @Column(name = "creator_name", nullable = false, length = 128)
    private String creatorName;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DRAFT";

    @Column(name = "readiness_score", nullable = false)
    @Builder.Default
    private Integer readinessScore = 0;

    @Column(name = "readiness_blockers", columnDefinition = "TEXT")
    private String readinessBlockers;

    @Column(name = "resolution_reference", length = 255)
    private String resolutionReference;

    @Column(name = "engineering_response_notes", columnDefinition = "TEXT")
    private String engineeringResponseNotes;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

