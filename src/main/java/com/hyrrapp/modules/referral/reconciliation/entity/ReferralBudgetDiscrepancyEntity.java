package com.hyrrapp.modules.referral.reconciliation.entity;

import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyCategory;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyInvestigationStatus;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancySeverity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "referral_budget_discrepancies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_rbd_reference", columnNames = {"discrepancy_reference"})
        },
        indexes = {
                @Index(name = "idx_rbd_run", columnList = "reconciliation_run_id"),
                @Index(name = "idx_rbd_company_status", columnList = "company_id, investigation_status"),
                @Index(name = "idx_rbd_campaign", columnList = "campaign_id"),
                @Index(name = "idx_rbd_category", columnList = "category"),
                @Index(name = "idx_rbd_severity", columnList = "severity")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralBudgetDiscrepancyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "discrepancy_reference", nullable = false, length = 64)
    private String discrepancyReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reconciliation_run_id", nullable = false)
    private ReferralBudgetReconciliationRunEntity reconciliationRun;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "campaign_id")
    private Long campaignId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private DiscrepancyCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private DiscrepancySeverity severity = DiscrepancySeverity.MEDIUM;

    @Column(name = "financial_record_type", nullable = false, length = 64)
    private String financialRecordType;

    @Column(name = "financial_record_id", length = 64)
    private String financialRecordId;

    @Column(name = "expected_amount", precision = 16, scale = 2)
    private BigDecimal expectedAmount;

    @Column(name = "observed_amount", precision = 16, scale = 2)
    private BigDecimal observedAmount;

    @Column(name = "difference_amount", precision = 16, scale = 2)
    private BigDecimal differenceAmount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "investigation_status", nullable = false, length = 32)
    @Builder.Default
    private DiscrepancyInvestigationStatus investigationStatus = DiscrepancyInvestigationStatus.OPEN;

    @Column(name = "assigned_to_user_id")
    private Long assignedToUserId;

    @Column(name = "resolution_reason", columnDefinition = "TEXT")
    private String resolutionReason;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "detection_evidence", columnDefinition = "TEXT")
    private String detectionEvidence;

    @OneToMany(mappedBy = "discrepancy", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ReferralDiscrepancyAuditLogEntity> auditLogs = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

