package com.hyrrapp.modules.referral.dispute.entity;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_credit_adjustments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ref_cred_adj_ref", columnNames = {"adjustment_reference"}),
                @UniqueConstraint(name = "uk_ref_cred_adj_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_ref_cred_adj_ref", columnList = "adjustment_reference"),
                @Index(name = "idx_ref_cred_adj_dispute", columnList = "dispute_id"),
                @Index(name = "idx_ref_cred_adj_wallet", columnList = "target_wallet_reference"),
                @Index(name = "idx_ref_cred_adj_status", columnList = "status"),
                @Index(name = "idx_ref_cred_adj_ledger_tx", columnList = "ledger_transaction_reference")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCreditAdjustmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "adjustment_reference", nullable = false, length = 64)
    private String adjustmentReference;

    @Column(name = "dispute_id", nullable = false)
    private Long disputeId;

    @Column(name = "dispute_reference", nullable = false, length = 64)
    private String disputeReference;

    @Column(name = "target_account_position_id", nullable = false)
    private Long targetAccountPositionId;

    @Column(name = "target_wallet_reference", nullable = false, length = 64)
    private String targetWalletReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_account_type", nullable = false, length = 48)
    private HirrCreditAccountType targetAccountType;

    @Column(name = "target_user_id")
    private Long targetUserId;

    @Column(name = "target_company_id")
    private Long targetCompanyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "adjustment_type", nullable = false, length = 64)
    private CreditAdjustmentType adjustmentType;

    @Column(name = "credit_delta", nullable = false, precision = 16, scale = 2)
    private BigDecimal creditDelta;

    @Column(name = "increase_balance", nullable = false)
    private Boolean increaseBalance;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private CreditAdjustmentStatus status = CreditAdjustmentStatus.REQUESTED;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "requested_by_user_id", nullable = false)
    private Long requestedByUserId;

    @Column(name = "requested_by_role", length = 64)
    private String requestedByRole;

    @Column(name = "authorized_by_user_id")
    private Long authorizedByUserId;

    @Column(name = "authorized_at")
    private LocalDateTime authorizedAt;

    @Column(name = "executed_by_user_id")
    private Long executedByUserId;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @Column(name = "ledger_transaction_reference", length = 64)
    private String ledgerTransactionReference;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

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
}

