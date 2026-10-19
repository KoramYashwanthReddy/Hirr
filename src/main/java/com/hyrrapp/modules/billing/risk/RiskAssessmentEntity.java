package com.hyrrapp.modules.billing.risk;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_risk_assessments", indexes = {
        @Index(name = "idx_risk_assess_subject", columnList = "subject_type, subject_id"),
        @Index(name = "idx_risk_assess_acc", columnList = "billing_account_id, created_at DESC"),
        @Index(name = "idx_risk_assess_category", columnList = "risk_category, created_at DESC"),
        @Index(name = "idx_risk_assess_status", columnList = "assessment_status"),
        @Index(name = "idx_risk_assess_created", columnList = "created_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskAssessmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false, unique = true, length = 128)
    private String assessmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_type", nullable = false, length = 50)
    private RiskAssessmentType assessmentType;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 50)
    private RiskSubjectType subjectType;

    @Column(name = "subject_id", nullable = false, length = 128)
    private String subjectId;

    @Column(name = "payment_order_id", length = 128)
    private String paymentOrderId;

    @Column(name = "payment_transaction_id")
    private Long paymentTransactionId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "risk_score", nullable = false)
    @Builder.Default
    private Integer riskScore = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_category", nullable = false, length = 30)
    @Builder.Default
    private RiskCategory riskCategory = RiskCategory.LOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "recommended_decision", nullable = false, length = 50)
    @Builder.Default
    private RiskDecision recommendedDecision = RiskDecision.ALLOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "applied_decision", nullable = false, length = 50)
    @Builder.Default
    private RiskDecision appliedDecision = RiskDecision.ALLOW;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_status", nullable = false, length = 30)
    @Builder.Default
    private RiskAssessmentStatus assessmentStatus = RiskAssessmentStatus.COMPLETED;

    @Column(name = "policy_id", length = 128)
    private String policyId;

    @Column(name = "policy_version")
    private Integer policyVersion;

    @Column(name = "processing_duration_ms")
    private Long processingDurationMs;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "client_ip", length = 45)
    private String clientIp;

    @Column(name = "safe_summary", length = 500)
    private String safeSummary;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void onPrePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    public void onPreUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
