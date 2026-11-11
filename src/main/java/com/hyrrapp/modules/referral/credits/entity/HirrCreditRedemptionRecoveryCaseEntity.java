package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionRecoveryState;
import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionWorkflowType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedemptionFailureClassification;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Persistent recovery tracking entity for cross-workflow Hirr Credits redemption operations
 * across Modules 66–69 (Module 70 Sections 4 & 5).
 */
@Entity
@Table(
        name = "hirr_credit_redemption_recovery_cases",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hc_rec_case_ref", columnNames = {"case_reference"}),
                @UniqueConstraint(name = "uk_hc_rec_case_wf_op", columnNames = {"workflow_type", "operation_reference"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditRedemptionRecoveryCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_reference", nullable = false, length = 64)
    private String caseReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "workflow_type", nullable = false, length = 48)
    private CreditRedemptionWorkflowType workflowType;

    @Column(name = "operation_reference", nullable = false, length = 64)
    private String operationReference;

    @Column(name = "operation_sub_type", length = 64)
    private String operationSubType;

    @Column(name = "account_position_id")
    private Long accountPositionId;

    @Column(name = "wallet_reference", length = 64)
    private String walletReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    private HirrCreditAccountType accountType;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "business_resource_type", length = 64)
    private String businessResourceType;

    @Column(name = "business_resource_id")
    private Long businessResourceId;

    @Column(name = "expected_credits", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal expectedCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "pricing_decision_reference", length = 64)
    private String pricingDecisionReference;

    @Column(name = "pricing_policy_code", length = 64)
    private String pricingPolicyCode;

    @Column(name = "pricing_policy_version")
    private Integer pricingPolicyVersion;

    @Column(name = "reservation_reference", length = 64)
    private String reservationReference;

    @Column(name = "consumption_tx_reference", length = 64)
    private String consumptionTxReference;

    @Column(name = "release_tx_reference", length = 64)
    private String releaseTxReference;

    @Column(name = "compensation_tx_reference", length = 64)
    private String compensationTxReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "recovery_state", nullable = false, length = 48)
    @Builder.Default
    private CreditRedemptionRecoveryState recoveryState = CreditRedemptionRecoveryState.REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_recovery_state", length = 48)
    private CreditRedemptionRecoveryState previousRecoveryState;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_classification", length = 48)
    private RedemptionFailureClassification failureClassification;

    @Column(name = "last_failure_code", length = 64)
    private String lastFailureCode;

    @Column(name = "last_failure_reason", columnDefinition = "TEXT")
    private String lastFailureReason;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private Integer maxRetries = 3;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "last_retry_at")
    private LocalDateTime lastRetryAt;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", length = 255)
    private String requestFingerprint;

    @Column(name = "correlation_id", length = 128)
    private String correlationId;

    @Column(name = "recovery_action_taken", length = 64)
    private String recoveryActionTaken;

    @Column(name = "recovery_notes", columnDefinition = "TEXT")
    private String recoveryNotes;

    @Column(name = "reconciled_at")
    private LocalDateTime reconciledAt;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.version == null) {
            this.version = 0L;
        }
        if (this.expectedCredits == null) {
            this.expectedCredits = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (this.recoveryState == null) {
            this.recoveryState = CreditRedemptionRecoveryState.REQUESTED;
        }
        if (this.retryCount == null) {
            this.retryCount = 0;
        }
        if (this.maxRetries == null) {
            this.maxRetries = 3;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

