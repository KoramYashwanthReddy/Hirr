package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_financial_adjustments",
        indexes = {
                @Index(name = "idx_fin_adj_account", columnList = "billing_account_id, created_at DESC"),
                @Index(name = "idx_fin_adj_status", columnList = "status"),
                @Index(name = "idx_fin_adj_ref", columnList = "adjustment_reference")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FinancialAdjustmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "adjustment_reference", nullable = false, unique = true, length = 100)
    private String adjustmentReference;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_type", nullable = false, length = 50)
    private FinancialAdjustmentType adjustmentType;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private FinancialAdjustmentStatus status = FinancialAdjustmentStatus.PENDING_APPROVAL;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "requested_by", nullable = false, length = 150)
    private String requestedBy;

    @Column(name = "approved_by", length = 150)
    private String approvedBy;

    @Column(name = "approval_notes", length = 500)
    private String approvalNotes;

    @Column(name = "ledger_entry_id")
    private Long ledgerEntryId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "posted_at")
    private LocalDateTime postedAt;
}
