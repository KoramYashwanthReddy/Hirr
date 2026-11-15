package com.hyrrapp.modules.support.trustsafety.appeals.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_repeat_analysis_records", indexes = {
        @Index(name = "idx_tsrar_target", columnList = "target_type, target_id"),
        @Index(name = "idx_tsrar_analyzed_at", columnList = "analyzed_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrustSafetyRepeatAnalysisRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "target_type", nullable = false, length = 64)
    private String targetType; // USER, COMPANY, JOB_POSTING, RECRUITER

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "target_name", length = 255)
    private String targetName;

    @Column(name = "qualifying_case_count", nullable = false)
    @Builder.Default
    private Integer qualifyingCaseCount = 0;

    @Column(name = "substantiated_finding_count", nullable = false)
    @Builder.Default
    private Integer substantiatedFindingCount = 0;

    @Column(name = "executed_enforcement_count", nullable = false)
    @Builder.Default
    private Integer executedEnforcementCount = 0;

    @Column(name = "overturned_appeals_excluded", nullable = false)
    @Builder.Default
    private Integer overturnedAppealsExcluded = 0;

    @Column(name = "pending_appeals_count", nullable = false)
    @Builder.Default
    private Integer pendingAppealsCount = 0;

    @Column(name = "related_investigation_references", columnDefinition = "TEXT")
    private String relatedInvestigationReferences;

    @Column(name = "matching_criteria_summary", nullable = false, columnDefinition = "TEXT")
    private String matchingCriteriaSummary;

    @Column(name = "pattern_flag_reason", nullable = false, columnDefinition = "TEXT")
    private String patternFlagReason;

    @Column(name = "confidence_assessment", nullable = false, length = 64)
    @Builder.Default
    private String confidenceAssessment = "HUMAN_VERIFICATION_REQUIRED";

    @Column(name = "human_reviewed", nullable = false)
    @Builder.Default
    private Boolean humanReviewed = false;

    @Column(name = "human_reviewer_id", length = 64)
    private String humanReviewerId;

    @Column(name = "human_review_notes", columnDefinition = "TEXT")
    private String humanReviewNotes;

    @Column(name = "human_reviewed_at")
    private LocalDateTime humanReviewedAt;

    @Column(name = "analyzed_at", nullable = false)
    @Builder.Default
    private LocalDateTime analyzedAt = LocalDateTime.now();
}

