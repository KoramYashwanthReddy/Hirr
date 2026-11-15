package com.hyrrapp.modules.support.technical.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_diagnostic_cases",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sdc_case_id", columnNames = {"case_id"}),
                @UniqueConstraint(name = "uk_sdc_case_reference", columnNames = {"case_reference"})
        },
        indexes = {
                @Index(name = "idx_sdc_case_id", columnList = "case_id"),
                @Index(name = "idx_sdc_case_ref", columnList = "case_reference"),
                @Index(name = "idx_sdc_ticket_ref", columnList = "ticket_reference"),
                @Index(name = "idx_sdc_status", columnList = "status"),
                @Index(name = "idx_sdc_assigned_eng", columnList = "assigned_engineer_id"),
                @Index(name = "idx_sdc_owning_team", columnList = "owning_team_id"),
                @Index(name = "idx_sdc_severity", columnList = "severity"),
                @Index(name = "idx_sdc_priority", columnList = "priority"),
                @Index(name = "idx_sdc_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDiagnosticCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", nullable = false, unique = true, length = 64)
    private String caseId;

    @Column(name = "case_reference", nullable = false, unique = true, length = 64)
    private String caseReference;

    @Column(name = "ticket_reference", length = 64)
    private String ticketReference;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "category", nullable = false, length = 64)
    @Builder.Default
    private String category = "SYSTEM_ERROR";

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM";

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "P3";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "OPEN";

    @Column(name = "assigned_engineer_id", length = 128)
    private String assignedEngineerId;

    @Column(name = "assigned_engineer_name", length = 128)
    private String assignedEngineerName;

    @Column(name = "owning_team_id", length = 64)
    private String owningTeamId;

    @Column(name = "owning_team_name", length = 128)
    private String owningTeamName;

    @Column(name = "environment", nullable = false, length = 64)
    @Builder.Default
    private String environment = "PRODUCTION";

    @Column(name = "affected_feature", length = 128)
    private String affectedFeature;

    @Column(name = "reproduction_status", nullable = false, length = 64)
    @Builder.Default
    private String reproductionStatus = "NOT_ATTEMPTED";

    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "resolution_cause_type", length = 64)
    private String resolutionCauseType;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "resolved_by", length = 128)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "reopened_by", length = 128)
    private String reopenedBy;

    @Column(name = "reopened_at")
    private LocalDateTime reopenedAt;

    @Column(name = "reopen_reason", columnDefinition = "TEXT")
    private String reopenReason;

    @Column(name = "reopen_count", nullable = false)
    @Builder.Default
    private Integer reopenCount = 0;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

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

