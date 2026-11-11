package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.RiskSeverity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_risk_findings",
        indexes = {
                @Index(name = "idx_ref_risk_finding_ass_id", columnList = "assessment_id"),
                @Index(name = "idx_ref_risk_finding_rule_code", columnList = "rule_code")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralRiskFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_id", nullable = false)
    private ReferralRiskAssessmentEntity assessment;

    @Column(name = "rule_code", nullable = false, length = 64)
    private String ruleCode;

    @Column(name = "rule_version", nullable = false)
    @Builder.Default
    private Integer ruleVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "finding_severity", nullable = false, length = 32)
    private RiskSeverity findingSeverity;

    @Column(name = "score_contribution", nullable = false)
    @Builder.Default
    private Integer scoreContribution = 0;

    @Column(name = "reason_code", nullable = false, length = 64)
    private String reasonCode;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "explanation", nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "evidence_reference")
    private String evidenceReference;

    @Column(name = "evidence_metadata", columnDefinition = "TEXT")
    private String evidenceMetadata;

    @Column(name = "evidence_timestamp")
    private LocalDateTime evidenceTimestamp;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

