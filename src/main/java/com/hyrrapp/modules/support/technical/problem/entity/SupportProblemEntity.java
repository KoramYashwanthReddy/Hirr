package com.hyrrapp.modules.support.technical.problem.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_problems",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sp_reference", columnNames = {"problem_reference"})
        },
        indexes = {
                @Index(name = "idx_sp_reference", columnList = "problem_reference"),
                @Index(name = "idx_sp_status", columnList = "status"),
                @Index(name = "idx_sp_severity", columnList = "severity"),
                @Index(name = "idx_sp_category", columnList = "category"),
                @Index(name = "idx_sp_assigned", columnList = "assigned_investigator_id"),
                @Index(name = "idx_sp_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportProblemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "problem_id")
    private Long problemId;

    @Column(name = "problem_reference", nullable = false, unique = true, length = 64)
    private String problemReference;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "summary", length = 1000)
    private String summary;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "category", nullable = false, length = 64)
    @Builder.Default
    private String category = "API_FAILURE";

    @Column(name = "classification", nullable = false, length = 64)
    @Builder.Default
    private String classification = "RECURRING_INCIDENT";

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "SEV2";

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "HIGH";

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "IDENTIFIED";

    @Column(name = "detection_source", nullable = false, length = 64)
    @Builder.Default
    private String detectionSource = "MANUAL";

    @Column(name = "affected_component", length = 128)
    private String affectedComponent;

    @Column(name = "affected_service", length = 128)
    private String affectedService;

    @Column(name = "affected_environment", length = 64)
    @Builder.Default
    private String affectedEnvironment = "PRODUCTION";

    @Column(name = "affected_version", length = 64)
    private String affectedVersion;

    @Column(name = "assigned_investigator_id", length = 128)
    private String assignedInvestigatorId;

    @Column(name = "assigned_investigator_name", length = 128)
    private String assignedInvestigatorName;

    @Column(name = "owning_team_id", length = 128)
    private String owningTeamId;

    @Column(name = "owning_team_name", length = 128)
    private String owningTeamName;

    @Column(name = "suspected_root_cause", columnDefinition = "TEXT")
    private String suspectedRootCause;

    @Column(name = "confirmed_root_cause", columnDefinition = "TEXT")
    private String confirmedRootCause;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "confirmed_by", length = 128)
    private String confirmedBy;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "linked_case_count", nullable = false)
    @Builder.Default
    private Integer linkedCaseCount = 0;

    @Column(name = "observed_failure_count", nullable = false)
    @Builder.Default
    private Integer observedFailureCount = 0;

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
