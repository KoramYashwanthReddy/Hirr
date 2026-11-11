package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.RiskAssessmentStatus;
import com.hyrrapp.modules.referral.model.RiskCategory;
import com.hyrrapp.modules.referral.model.RiskRecommendedAction;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "referral_risk_assessments",
        indexes = {
                @Index(name = "idx_ref_risk_ass_company_referral", columnList = "company_id, referral_id"),
                @Index(name = "idx_ref_risk_ass_referral_date", columnList = "referral_id, assessed_at DESC"),
                @Index(name = "idx_ref_risk_ass_company_cat", columnList = "company_id, risk_category"),
                @Index(name = "idx_ref_risk_ass_company_review", columnList = "company_id, requires_human_review")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRiskAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_reference", nullable = false, unique = true, length = 64)
    private String assessmentReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "referral_id", nullable = false)
    private Long referralId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Column(name = "activity_type", nullable = false, length = 64)
    @Builder.Default
    private String activityType = "REFERRAL_SUBMISSION";

    @Column(name = "activity_reference", length = 128)
    private String activityReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_status", nullable = false, length = 32)
    @Builder.Default
    private RiskAssessmentStatus assessmentStatus = RiskAssessmentStatus.COMPLETED;

    @Column(name = "risk_score", nullable = false)
    @Builder.Default
    private Integer riskScore = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_category", nullable = false, length = 32)
    @Builder.Default
    private RiskCategory riskCategory = RiskCategory.LOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "recommended_action", nullable = false, length = 32)
    @Builder.Default
    private RiskRecommendedAction recommendedAction = RiskRecommendedAction.ALLOW;

    @Column(name = "requires_human_review", nullable = false)
    @Builder.Default
    private Boolean requiresHumanReview = false;

    @Column(name = "rule_set_version", nullable = false, length = 32)
    @Builder.Default
    private String ruleSetVersion = "v1.0";

    @Column(name = "scoring_policy_version", nullable = false, length = 32)
    @Builder.Default
    private String scoringPolicyVersion = "RISK-POL-V1";

    @Column(name = "algorithm_version", nullable = false, length = 64)
    @Builder.Default
    private String algorithmVersion = "DETERMINISTIC_WEIGHTED_CLAMP_V1";

    @Column(name = "explanation_summary", columnDefinition = "TEXT")
    private String explanationSummary;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "assessed_by_user_id")
    private Long assessedByUserId;

    @Column(name = "assessed_at", nullable = false)
    private LocalDateTime assessedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReferralRiskFindingEntity> findings = new ArrayList<>();
}

