package com.hyrrapp.modules.support.improvement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "qip_assessments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FollowUpAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false, unique = true, length = 64)
    private String assessmentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", referencedColumnName = "plan_id", nullable = false)
    private ImprovementPlanEntity plan;

    @Column(name = "assessment_period", nullable = false, length = 64)
    private String assessmentPeriod;

    @Column(name = "baseline_summary", columnDefinition = "TEXT")
    private String baselineSummary;

    @Column(name = "observed_result_summary", columnDefinition = "TEXT")
    private String observedResultSummary;

    @Column(name = "overall_outcome", nullable = false, length = 32)
    private String overallOutcome; // ACHIEVED, PARTIALLY_ACHIEVED, NOT_ACHIEVED, INSUFFICIENT_DATA, NOT_APPLICABLE

    @Column(name = "explanation", nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "limitations", columnDefinition = "TEXT")
    private String limitations;

    @Column(name = "follow_up_recommendation", columnDefinition = "TEXT")
    private String followUpRecommendation;

    @Column(name = "assessor_id", nullable = false)
    private Long assessorId;

    @Column(name = "assessed_at", nullable = false)
    @Builder.Default
    private LocalDateTime assessedAt = LocalDateTime.now();

    @Column(name = "verified_by_id")
    private Long verifiedById;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "verification_status", nullable = false, length = 32)
    @Builder.Default
    private String verificationStatus = "UNVERIFIED"; // UNVERIFIED, VERIFIED, REJECTED

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}

