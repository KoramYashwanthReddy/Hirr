package com.hyrrapp.modules.recommendation.governance.entity;

import com.hyrrapp.modules.recommendation.governance.enums.FindingReviewStatus;
import com.hyrrapp.modules.recommendation.governance.enums.FindingSeverity;
import com.hyrrapp.modules.recommendation.governance.enums.GovernanceFindingType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Reviewable recommendation quality anomaly or governance defect finding (Module 32).
 */
@Entity
@Table(
        name = "recommendation_governance_findings",
        indexes = {
                @Index(name = "idx_rec_finding_id", columnList = "finding_id", unique = true),
                @Index(name = "idx_rec_finding_eval_run", columnList = "evaluation_run_id"),
                @Index(name = "idx_rec_finding_status_sev", columnList = "review_status, severity"),
                @Index(name = "idx_rec_finding_company", columnList = "company_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendationGovernanceFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_id", nullable = false, unique = true, length = 64)
    private String findingId;

    @Column(name = "evaluation_run_id", length = 64)
    private String evaluationRunId;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "finding_type", nullable = false, length = 40)
    private GovernanceFindingType findingType;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 20)
    private FindingSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 32)
    @Builder.Default
    private FindingReviewStatus reviewStatus = FindingReviewStatus.NEW;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "description", nullable = false, length = 2000)
    private String description;

    @Column(name = "impact_assessment", length = 1000)
    private String impactAssessment;

    @Column(name = "recommended_remediation", length = 1000)
    private String recommendedRemediation;

    @Column(name = "reviewed_by", length = 100)
    private String reviewedBy;

    @Column(name = "review_notes", length = 2000)
    private String reviewNotes;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

