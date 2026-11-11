package com.hyrrapp.modules.referral.entity;

import com.hyrrapp.modules.referral.model.EligibilityEvaluationOutcome;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_bounty_evaluations",
        indexes = {
                @Index(name = "idx_ref_bounty_eval_comp_ref", columnList = "company_id, referral_id"),
                @Index(name = "idx_ref_bounty_eval_milestone", columnList = "referral_id, evaluated_milestone"),
                @Index(name = "idx_ref_bounty_eval_idem", columnList = "idempotency_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralBountyEvaluationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "referral_id", nullable = false)
    private Long referralId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "rule_id")
    private Long ruleId;

    @Column(name = "rule_version", nullable = false)
    @Builder.Default
    private Integer ruleVersion = 1;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluation_outcome", nullable = false, length = 50)
    private EligibilityEvaluationOutcome evaluationOutcome;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluated_milestone", nullable = false, length = 64)
    private RewardMilestone evaluatedMilestone;

    @Column(name = "evaluated_amount", precision = 14, scale = 2)
    private BigDecimal evaluatedAmount;

    @Column(length = 3)
    private String currency;

    @Column(name = "reason_code", nullable = false, length = 64)
    private String reasonCode;

    @Column(name = "reason_message", columnDefinition = "TEXT")
    private String reasonMessage;

    @Column(name = "evidence_json", columnDefinition = "TEXT")
    private String evidenceJson;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "evaluated_by_user_id")
    private Long evaluatedByUserId;

    @Column(name = "evaluated_at", nullable = false, updatable = false)
    private LocalDateTime evaluatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.evaluatedAt == null) {
            this.evaluatedAt = LocalDateTime.now();
        }
    }
}
