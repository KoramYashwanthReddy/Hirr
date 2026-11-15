package com.hyrrapp.modules.support.trustsafety.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_investigations", indexes = {
        @Index(name = "idx_tsi_reference", columnList = "investigation_reference"),
        @Index(name = "idx_tsi_status", columnList = "status"),
        @Index(name = "idx_tsi_severity", columnList = "severity"),
        @Index(name = "idx_tsi_category", columnList = "category"),
        @Index(name = "idx_tsi_confidentiality", columnList = "confidentiality_level"),
        @Index(name = "idx_tsi_assigned_investigator", columnList = "assigned_investigator_id"),
        @Index(name = "idx_tsi_assigned_team", columnList = "assigned_team_id"),
        @Index(name = "idx_tsi_due_date", columnList = "due_date"),
        @Index(name = "idx_tsi_created_at", columnList = "created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyInvestigationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investigation_reference", nullable = false, unique = true, length = 64)
    private String investigationReference;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "initial_summary", nullable = false, columnDefinition = "TEXT")
    private String initialSummary;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "OPEN";

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM";

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "MEDIUM";

    @Column(name = "confidentiality_level", nullable = false, length = 64)
    @Builder.Default
    private String confidentialityLevel = "CONFIDENTIAL";

    @Column(name = "reporting_source", nullable = false, length = 64)
    @Builder.Default
    private String reportingSource = "INTERNAL_DETECTION";

    @Column(name = "assigned_investigator_id", length = 64)
    private String assignedInvestigatorId;

    @Column(name = "assigned_investigator_name", length = 255)
    private String assignedInvestigatorName;

    @Column(name = "assigned_team_id", length = 64)
    private String assignedTeamId;

    @Column(name = "assigned_team_name", length = 255)
    private String assignedTeamName;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "due_date")
    private LocalDateTime dueDate;

    @Column(name = "escalated", nullable = false)
    @Builder.Default
    private Boolean escalated = false;

    @Column(name = "escalated_at")
    private LocalDateTime escalatedAt;

    @Column(name = "escalation_reason", columnDefinition = "TEXT")
    private String escalationReason;

    @Column(name = "escalated_by_id", length = 64)
    private String escalatedById;

    @Column(name = "escalated_to_role", length = 64)
    private String escalatedToRole;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "closure_reason", length = 64)
    private String closureReason;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "closed_by_id", length = 64)
    private String closedById;

    @Column(name = "closed_by_name", length = 255)
    private String closedByName;

    @Column(name = "reopened_at")
    private LocalDateTime reopenedAt;

    @Column(name = "reopened_by_id", length = 64)
    private String reopenedById;

    @Column(name = "reopened_by_name", length = 255)
    private String reopenedByName;

    @Column(name = "reopening_reason", columnDefinition = "TEXT")
    private String reopeningReason;

    @Column(name = "previous_closure_reason", length = 64)
    private String previousClosureReason;

    @Column(name = "previous_resolution_summary", columnDefinition = "TEXT")
    private String previousResolutionSummary;

    @Column(name = "has_conflict_of_interest", nullable = false)
    @Builder.Default
    private Boolean hasConflictOfInterest = false;

    @Column(name = "conflict_details", columnDefinition = "TEXT")
    private String conflictDetails;

    @Column(name = "conflict_override_approved", nullable = false)
    @Builder.Default
    private Boolean conflictOverrideApproved = false;

    @Column(name = "conflict_override_by_id", length = 64)
    private String conflictOverrideById;

    @Column(name = "conflict_override_by_name", length = 255)
    private String conflictOverrideByName;

    @Column(name = "conflict_override_reason", columnDefinition = "TEXT")
    private String conflictOverrideReason;

    @Column(name = "created_by_id", nullable = false, length = 64)
    private String createdById;

    @Column(name = "created_by_name", nullable = false, length = 255)
    private String createdByName;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

