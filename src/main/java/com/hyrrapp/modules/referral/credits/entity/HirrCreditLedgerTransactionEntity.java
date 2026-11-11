package com.hyrrapp.modules.referral.credits.entity;

import com.hyrrapp.modules.referral.credits.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hirr_credit_ledger_transactions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_hirr_cred_ledger_tx_ref", columnNames = {"transaction_reference"}),
                @UniqueConstraint(name = "uk_hirr_cred_ledger_tx_idem", columnNames = {"idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_hirr_cred_tx_acct_created", columnList = "account_position_id, created_at DESC"),
                @Index(name = "idx_hirr_cred_tx_award", columnList = "credit_award_id, created_at ASC"),
                @Index(name = "idx_hirr_cred_tx_comp", columnList = "company_id, created_at DESC"),
                @Index(name = "idx_hirr_cred_tx_user", columnList = "owner_user_id, created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HirrCreditLedgerTransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_reference", nullable = false, length = 64)
    private String transactionReference;

    @Column(name = "account_position_id", nullable = false)
    private Long accountPositionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 48)
    @Builder.Default
    private HirrCreditAccountType accountType = HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;

    @Column(name = "owner_user_id")
    private Long ownerUserId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "credit_award_id")
    private Long creditAwardId;

    @Column(name = "credit_award_reference", length = 64)
    private String creditAwardReference;

    @Column(name = "referral_submission_id")
    private Long referralSubmissionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 64)
    private HirrCreditTransactionType transactionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 64)
    private HirrCreditSourceType sourceType;

    @Enumerated(EnumType.STRING)
    @Column(name = "reward_unit_type", nullable = false, length = 32)
    @Builder.Default
    private RewardUnitType rewardUnitType = RewardUnitType.HIRR_CREDITS;

    @Column(name = "credit_quantity", nullable = false, precision = 16, scale = 2)
    private BigDecimal creditQuantity;

    @Column(name = "pending_before", nullable = false, precision = 16, scale = 2)
    private BigDecimal pendingBefore;

    @Column(name = "pending_after", nullable = false, precision = 16, scale = 2)
    private BigDecimal pendingAfter;

    @Column(name = "available_before", nullable = false, precision = 16, scale = 2)
    private BigDecimal availableBefore;

    @Column(name = "available_after", nullable = false, precision = 16, scale = 2)
    private BigDecimal availableAfter;

    @Column(name = "reserved_before", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal reservedBefore = BigDecimal.ZERO;

    @Column(name = "reserved_after", nullable = false, precision = 16, scale = 2)
    @Builder.Default
    private BigDecimal reservedAfter = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_state_before", length = 32)
    private CreditRewardLifecycleState lifecycleStateBefore;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_state_after", nullable = false, length = 32)
    private CreditRewardLifecycleState lifecycleStateAfter;

    @Column(name = "policy_reference", length = 64)
    private String policyReference;

    @Column(name = "policy_version")
    private Integer policyVersion;

    @Column(name = "monetary_correlation_ref", length = 64)
    private String monetaryCorrelationRef;

    @Column(name = "compensated_transaction_id")
    private Long compensatedTransactionId;

    @Column(name = "signed_credit_delta", precision = 16, scale = 2)
    private BigDecimal signedCreditDelta;

    @Column(name = "related_transaction_reference", length = 64)
    private String relatedTransactionReference;

    @Column(name = "transaction_status", nullable = false, length = 32)
    @Builder.Default
    private String transactionStatus = "COMMITTED";

    @Column(name = "source_event_reference", length = 128)
    private String sourceEventReference;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "actor_role", length = 64)
    private String actorRole;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

