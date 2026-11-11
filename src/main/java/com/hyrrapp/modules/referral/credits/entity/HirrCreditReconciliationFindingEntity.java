package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionWorkflowType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Persistent discrepancy finding detected by the Module 70 Credit Redemption Reconciliation Engine.
 * Enforces uniqueness on {@code discrepancyKey} so repeated scans never create duplicate findings
 * or duplicate corrective ledger transactions.
 */
@Entity
@Table(
        name = "hirr_credit_reconciliation_findings",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hc_recon_finding_ref", columnNames = {"finding_reference"}),
                @UniqueConstraint(name = "uk_hc_recon_finding_disc_key", columnNames = {"discrepancy_key"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditReconciliationFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "finding_reference", nullable = false, length = 64)
    private String findingReference;

    @Column(name = "run_id", nullable = false)
    private Long runId;

    @Column(name = "run_reference", nullable = false, length = 64)
    private String runReference;

    @Column(name = "discrepancy_key", nullable = false, length = 190)
    private String discrepancyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 48)
    private CreditReconciliationCategory category;

    @Column(name = "discrepancy_type", nullable = false, length = 64)
    private String discrepancyType;

    @Column(name = "severity", nullable = false, length = 24)
    @Builder.Default
    private String severity = "HIGH";

    @Enumerated(EnumType.STRING)
    @Column(name = "workflow_type", length = 48)
    private CreditRedemptionWorkflowType workflowType;

    @Column(name = "account_position_id")
    private Long accountPositionId;

    @Column(name = "wallet_reference", length = 64)
    private String walletReference;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "operation_reference", length = 64)
    private String operationReference;

    @Column(name = "reservation_reference", length = 64)
    private String reservationReference;

    @Column(name = "ledger_tx_reference", length = 64)
    private String ledgerTxReference;

    @Column(name = "business_resource_type", length = 64)
    private String businessResourceType;

    @Column(name = "business_resource_id")
    private Long businessResourceId;

    @Column(name = "expected_credits", precision = 16, scale = 2)
    private BigDecimal expectedCredits;

    @Column(name = "actual_credits", precision = 16, scale = 2)
    private BigDecimal actualCredits;

    @Column(name = "credit_discrepancy_delta", precision = 16, scale = 2)
    private BigDecimal creditDiscrepancyDelta;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_status", nullable = false, length = 48)
    @Builder.Default
    private CreditReconciliationFindingStatus resolutionStatus = CreditReconciliationFindingStatus.OPEN;

    @Column(name = "corrective_action_taken", length = 64)
    private String correctiveActionTaken;

    @Column(name = "corrective_tx_reference", length = 64)
    private String correctiveTxReference;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "evidence_summary", columnDefinition = "TEXT")
    private String evidenceSummary;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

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
        if (this.severity == null) {
            this.severity = "HIGH";
        }
        if (this.resolutionStatus == null) {
            this.resolutionStatus = CreditReconciliationFindingStatus.OPEN;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

