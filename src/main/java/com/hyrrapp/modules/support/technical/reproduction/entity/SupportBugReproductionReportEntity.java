package com.hyrrapp.modules.support.technical.reproduction.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_bug_reproduction_reports",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sbrr_report_id", columnNames = {"report_id"})
        },
        indexes = {
                @Index(name = "idx_sbrr_report_id", columnList = "report_id"),
                @Index(name = "idx_sbrr_case_id", columnList = "case_id"),
                @Index(name = "idx_sbrr_outcome", columnList = "reproduction_outcome"),
                @Index(name = "idx_sbrr_status", columnList = "status"),
                @Index(name = "idx_sbrr_assigned", columnList = "assigned_investigator_id"),
                @Index(name = "idx_sbrr_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBugReproductionReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_id", nullable = false, unique = true, length = 64)
    private String reportId;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "problem_summary", nullable = false, columnDefinition = "TEXT")
    private String problemSummary;

    @Column(name = "preconditions", columnDefinition = "TEXT")
    private String preconditions;

    @Column(name = "reproduction_outcome", nullable = false, length = 64)
    @Builder.Default
    private String reproductionOutcome = "NOT_ATTEMPTED";

    @Column(name = "frequency", nullable = false, length = 32)
    @Builder.Default
    private String frequency = "ALWAYS";

    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private String severity = "MEDIUM";

    @Column(name = "environment", nullable = false, length = 64)
    @Builder.Default
    private String environment = "PRODUCTION";

    @Column(name = "app_version", length = 64)
    private String appVersion;

    @Column(name = "suspected_component", length = 128)
    private String suspectedComponent;

    @Column(name = "reporter_id", nullable = false, length = 128)
    private String reporterId;

    @Column(name = "reporter_name", nullable = false, length = 128)
    private String reporterName;

    @Column(name = "assigned_investigator_id", length = 128)
    private String assignedInvestigatorId;

    @Column(name = "assigned_investigator_name", length = 128)
    private String assignedInvestigatorName;

    @Column(name = "verification_notes", columnDefinition = "TEXT")
    private String verificationNotes;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DRAFT";

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private Integer attemptCount = 0;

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

