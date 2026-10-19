package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_account_credit_balances",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_acct_credit_bal_curr", columnNames = {"billing_account_id", "currency"})
        },
        indexes = {
                @Index(name = "idx_credit_bal_account", columnList = "billing_account_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccountCreditBalanceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "available_balance", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal availableBalance = BigDecimal.ZERO;

    @Column(name = "pending_balance", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal pendingBalance = BigDecimal.ZERO;

    @Column(name = "lifetime_granted", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal lifetimeGranted = BigDecimal.ZERO;

    @Column(name = "lifetime_consumed", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal lifetimeConsumed = BigDecimal.ZERO;

    @Column(name = "lifetime_refunded", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal lifetimeRefunded = BigDecimal.ZERO;

    @Column(name = "last_entry_reference", length = 100)
    private String lastEntryReference;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
