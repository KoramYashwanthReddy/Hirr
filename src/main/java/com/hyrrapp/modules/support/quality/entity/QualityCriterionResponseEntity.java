package com.hyrrapp.modules.support.quality.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "sq_criterion_responses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityCriterionResponseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "response_id", nullable = false, unique = true, length = 64)
    private String responseId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "review_id", referencedColumnName = "review_id", nullable = false)
    private QualityReviewEntity review;

    @Column(name = "criterion_id", nullable = false, length = 64)
    private String criterionId;

    @Column(name = "criterion_title", nullable = false)
    private String criterionTitle;

    @Column(name = "criterion_category", nullable = false, length = 64)
    private String criterionCategory;

    @Column(name = "response_value", length = 128)
    private String responseValue; // e.g. "PASS", "FAIL", "5", "YES", "NO", "NA"

    @Column(name = "awarded_points", nullable = false)
    @Builder.Default
    private Double awardedPoints = 0.0;

    @Column(name = "max_points", nullable = false)
    @Builder.Default
    private Double maxPoints = 10.0;

    @Column(name = "is_not_applicable", nullable = false)
    @Builder.Default
    private Boolean isNotApplicable = false;

    @Column(name = "critical_failure_flag", nullable = false)
    @Builder.Default
    private Boolean criticalFailureFlag = false;

    @Column(name = "evidence_reference", length = 128)
    private String evidenceReference;

    @Column(name = "evidence_summary", columnDefinition = "TEXT")
    private String evidenceSummary;

    @Column(name = "reviewer_comment", columnDefinition = "TEXT")
    private String reviewerComment;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

