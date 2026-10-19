package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_financial_ledger_entries",
        indexes = {
                @Index(name = "idx_fin_ledger_account", columnList = "billing_account_id, created_at DESC"),
                @Index(name = "idx_fin_ledger_entry_ref", columnList = "entry_reference"),
                @Index(name = "idx_fin_ledger_idemp", columnList = "idempotency_key"),
                @Index(name = "idx_fin_ledger_src", columnList = "source_transaction_type, source_transaction_id"),
                @Index(name = "idx_fin_ledger_cat", columnList = "account_category, entry_type")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FinancialLedgerEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "entry_reference", nullable = false, unique = true, length = 100)
    private String entryReference;

    @Column(name = "posting_group_id", length = 100)
    private String postingGroupId;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_category", nullable = false, length = 50)
    @Builder.Default
    private FinancialLedgerAccountCategory accountCategory = FinancialLedgerAccountCategory.CUSTOMER_CREDIT;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 50)
    private FinancialLedgerEntryType entryType;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 10)
    private FinancialLedgerDirection direction;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "signed_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal signedAmount;

    @Column(name = "balance_after", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal balanceAfter = BigDecimal.ZERO;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "idempotency_key", unique = true, length = 150)
    private String idempotencyKey;

    @Column(name = "source_transaction_type", length = 50)
    private String sourceTransactionType;

    @Column(name = "source_transaction_id", length = 150)
    private String sourceTransactionId;

    @Column(name = "business_reason", length = 500)
    private String businessReason;

    @Column(name = "reversal_of_entry_id")
    private Long reversalOfEntryId;

    @Column(name = "created_by", nullable = false, length = 150)
    @Builder.Default
    private String createdBy = "SYSTEM";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
