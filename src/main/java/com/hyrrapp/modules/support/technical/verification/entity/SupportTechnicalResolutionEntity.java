package com.hyrrapp.modules.support.technical.verification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_technical_resolutions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_str_reference", columnNames = {"resolution_reference"})
        },
        indexes = {
                @Index(name = "idx_str_reference", columnList = "resolution_reference"),
                @Index(name = "idx_str_case_id", columnList = "case_id"),
                @Index(name = "idx_str_problem_id", columnList = "problem_id"),
                @Index(name = "idx_str_handoff_id", columnList = "handoff_id"),
                @Index(name = "idx_str_status", columnList = "status"),
                @Index(name = "idx_str_company_id", columnList = "company_id"),
                @Index(name = "idx_str_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTechnicalResolutionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "resolution_reference", nullable = false, unique = true, length = 64)
    private String resolutionReference;

    @Column(name = "case_id", length = 64)
    private String caseId;

    @Column(name = "problem_id")
    private Long problemId;

    @Column(name = "handoff_id", length = 64)
    private String handoffId;

    @Column(name = "corrective_action_id")
    private Long correctiveActionId;

    @Column(name = "company_id", length = 64)
    @Builder.Default
    private String companyId = "COMPANY_DEFAULT";

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "technical_summary", columnDefinition = "TEXT")
    private String technicalSummary;

    @Column(name = "proposed_fix_description", nullable = false, columnDefinition = "TEXT")
    private String proposedFixDescription;

    @Column(name = "root_cause_reference", length = 128)
    private String rootCauseReference;

    @Column(name = "affected_component", length = 128)
    private String affectedComponent;

    @Column(name = "affected_environment", length = 64)
    @Builder.Default
    private String affectedEnvironment = "PRODUCTION";

    @Column(name = "affected_version", length = 64)
    private String affectedVersion;

    @Column(name = "fix_version", length = 64)
    private String fixVersion;

    @Column(name = "implementation_reference", length = 255)
    private String implementationReference;

    @Column(name = "author_id", nullable = false, length = 64)
    private String authorId;

    @Column(name = "author_name", nullable = false, length = 128)
    private String authorName;

    @Column(name = "responsible_team", length = 128)
    private String responsibleTeam;

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "DRAFT";

    @Column(name = "verification_outcome", nullable = false, length = 64)
    @Builder.Default
    private String verificationOutcome = "NOT_STARTED";

    @Column(name = "mandatory_criteria_count")
    @Builder.Default
    private Integer mandatoryCriteriaCount = 0;

    @Column(name = "passed_criteria_count")
    @Builder.Default
    private Integer passedCriteriaCount = 0;

    @Column(name = "failed_criteria_count")
    @Builder.Default
    private Integer failedCriteriaCount = 0;

    @Column(name = "blocked_criteria_count")
    @Builder.Default
    private Integer blockedCriteriaCount = 0;

    @Column(name = "reopen_count")
    @Builder.Default
    private Integer reopenCount = 0;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "reopen_reason", columnDefinition = "TEXT")
    private String reopenReason;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "rejected_at")
    private LocalDateTime rejectedAt;

    @Column(name = "reopened_at")
    private LocalDateTime reopenedAt;

    @Column(name = "approved_by_id", length = 64)
    private String approvedById;

    @Column(name = "approved_by_name", length = 128)
    private String approvedByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version")
    @Builder.Default
    private Long version = 0L;
}

