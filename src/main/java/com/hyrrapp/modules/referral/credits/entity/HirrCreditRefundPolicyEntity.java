package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Versioned policy entity governing credit refunds, cancellation adjustments,
 * and spent-credit award reversals (Module 71).
 */
@Entity
@Table(
        name = "hirr_credit_refund_policies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hc_ref_pol_code_ver", columnNames = {"policy_code", "policy_version"})
        },
        indexes = {
                @Index(name = "idx_hc_ref_pol_lookup", columnList = "adjustment_category, target_workflow_type, policy_status, policy_version")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditRefundPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_code", nullable = false, length = 64)
    private String policyCode;

    @Column(name = "policy_version", nullable = false)
    @Builder.Default
    private Integer policyVersion = 1;

    @Column(name = "policy_name", nullable = false, length = 150)
    private String policyName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_category", nullable = false, length = 48)
    private CreditAdjustmentCategory adjustmentCategory;

    @Column(name = "target_workflow_type", nullable = false, length = 48)
    private String targetWorkflowType;

    @Column(name = "target_feature_type", length = 64)
    private String targetFeatureType;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason_type", length = 64)
    private CreditReversalReasonType reasonType;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_mode", nullable = false, length = 48)
    @Builder.Default
    private CreditRefundCalculationMode calculationMode = CreditRefundCalculationMode.PRORATED_UNUSED;

    @Column(name = "max_refund_percentage", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal maxRefundPercentage = new BigDecimal("100.00");

    @Column(name = "cancellation_window_hours")
    private Integer cancellationWindowHours;

    @Column(name = "allow_partial_refund", nullable = false)
    @Builder.Default
    private Boolean allowPartialRefund = true;

    @Column(name = "allow_after_benefit_started", nullable = false)
    @Builder.Default
    private Boolean allowAfterBenefitStarted = true;

    @Column(name = "allow_after_benefit_completed", nullable = false)
    @Builder.Default
    private Boolean allowAfterBenefitCompleted = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "spent_credit_reversal_mode", nullable = false, length = 48)
    @Builder.Default
    private SpentCreditReversalPolicyMode spentCreditReversalMode = SpentCreditReversalPolicyMode.ALLOW_DEFICIT_WITH_RESTRICTION;

    @Column(name = "approval_required_threshold_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal approvalRequiredThresholdCredits = new BigDecimal("500.00");

    @Column(name = "require_separation_of_duties", nullable = false)
    @Builder.Default
    private Boolean requireSeparationOfDuties = true;

    @Column(name = "policy_status", nullable = false, length = 32)
    @Builder.Default
    private String policyStatus = "ACTIVE";

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onPrePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (this.effectiveFrom == null) {
            this.effectiveFrom = now;
        }
        if (this.policyStatus == null) {
            this.policyStatus = "ACTIVE";
        }
        if (this.policyVersion == null || this.policyVersion <= 0) {
            this.policyVersion = 1;
        }
        if (this.maxRefundPercentage == null) {
            this.maxRefundPercentage = new BigDecimal("100.00");
        }
        if (this.approvalRequiredThresholdCredits == null) {
            this.approvalRequiredThresholdCredits = new BigDecimal("500.00");
        }
    }
}

