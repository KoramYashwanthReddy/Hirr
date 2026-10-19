package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_revenue_snapshots", uniqueConstraints = {
        @UniqueConstraint(name = "uq_billing_rev_snapshot", columnNames = {"snapshot_date", "period_type", "currency"})
}, indexes = {
        @Index(name = "idx_billing_rev_snapshot_date", columnList = "snapshot_date, period_type"),
        @Index(name = "idx_billing_rev_snapshot_curr", columnList = "currency")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevenueMetricSnapshotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "period_type", nullable = false, length = 30)
    private String periodType;

    @Column(nullable = false, length = 10)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal mrr = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal arr = BigDecimal.ZERO;

    @Column(name = "new_mrr", nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal newMrr = BigDecimal.ZERO;

    @Column(name = "expansion_mrr", nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal expansionMrr = BigDecimal.ZERO;

    @Column(name = "contraction_mrr", nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal contractionMrr = BigDecimal.ZERO;

    @Column(name = "churned_mrr", nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal churnedMrr = BigDecimal.ZERO;

    @Column(name = "net_new_mrr", nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal netNewMrr = BigDecimal.ZERO;

    @Column(name = "active_subscriptions_count", nullable = false)
    @Builder.Default
    private long activeSubscriptionsCount = 0L;

    @Column(name = "active_accounts_count", nullable = false)
    @Builder.Default
    private long activeAccountsCount = 0L;

    @Column(nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal arpa = BigDecimal.ZERO;

    @Column(name = "data_completeness", nullable = false, length = 20)
    @Builder.Default
    private String dataCompleteness = "COMPLETE";

    @Column(name = "calculation_version", nullable = false, length = 20)
    @Builder.Default
    private String calculationVersion = "v1";

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
