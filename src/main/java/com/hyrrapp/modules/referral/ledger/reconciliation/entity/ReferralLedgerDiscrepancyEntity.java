package com.hyrrapp.modules.referral.ledger.reconciliation.entity;

import com.hyrrapp.modules.referral.ledger.reconciliation.enums.FinancialRecordType;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyCategory;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancySeverity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_ledger_discrepancies",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_ledger_disc_ref", columnNames = {"discrepancy_reference"})
        },
        indexes = {
                @Index(name = "idx_ref_ledger_disc_run", columnList = "reconciliation_run_id"),
                @Index(name = "idx_ref_ledger_disc_fingerprint", columnList = "fingerprint"),
                @Index(name = "idx_ref_ledger_disc_comp_status", columnList = "company_id, status"),
                @Index(name = "idx_ref_ledger_disc_cat", columnList = "category"),
                @Index(name = "idx_ref_ledger_disc_sev", columnList = "severity"),
                @Index(name = "idx_ref_ledger_disc_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralLedgerDiscrepancyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "discrepancy_reference", nullable = false, length = 64)
    private String discrepancyReference;

    @Column(name = "fingerprint", nullable = false, length = 255)
    private String fingerprint;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reconciliation_run_id", nullable = false)
    private ReferralLedgerReconciliationRunEntity reconciliationRun;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 64)
    private LedgerDiscrepancyCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private LedgerDiscrepancySeverity severity = LedgerDiscrepancySeverity.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "financial_record_type", nullable = false, length = 64)
    private FinancialRecordType financialRecordType;

    @Column(name = "financial_record_id", nullable = false, length = 128)
    private String financialRecordId;

    @Column(name = "expected_condition", nullable = false, columnDefinition = "TEXT")
    private String expectedCondition;

    @Column(name = "observed_condition", nullable = false, columnDefinition = "TEXT")
    private String observedCondition;

    @Column(name = "discrepancy_amount", precision = 18, scale = 4)
    private BigDecimal discrepancyAmount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private LedgerDiscrepancyStatus status = LedgerDiscrepancyStatus.NEWLY_DETECTED;

    @Column(name = "resolution_reference", length = 128)
    private String resolutionReference;

    @Column(name = "investigation_notes", columnDefinition = "TEXT")
    private String investigationNotes;

    @Column(name = "first_detected_at", nullable = false)
    @Builder.Default
    private LocalDateTime firstDetectedAt = LocalDateTime.now();

    @Column(name = "last_detected_at", nullable = false)
    @Builder.Default
    private LocalDateTime lastDetectedAt = LocalDateTime.now();

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by_user_id")
    private Long resolvedByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

