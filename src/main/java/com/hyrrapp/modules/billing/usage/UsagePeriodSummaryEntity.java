package com.hyrrapp.modules.billing.usage;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_usage_period_summaries", indexes = {
        @Index(name = "idx_period_summary_acc_status", columnList = "billing_account_id, status"),
        @Index(name = "idx_period_summary_period", columnList = "period_start, period_end"),
        @Index(name = "idx_period_summary_metric", columnList = "metric_key")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uq_period_summary_acc_metric_period", columnNames = {"billing_account_id", "metric_key", "period_start", "period_end"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsagePeriodSummaryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "metric_key", nullable = false, length = 100)
    private String metricKey;

    @Column(name = "period_start", nullable = false)
    private LocalDateTime periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDateTime periodEnd;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    @Builder.Default
    private PeriodSummaryStatus status = PeriodSummaryStatus.OPEN;

    @Column(name = "raw_usage_quantity", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal rawUsageQuantity = BigDecimal.ZERO;

    @Column(name = "adjustments_quantity", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal adjustmentsQuantity = BigDecimal.ZERO;

    @Column(name = "net_usage_quantity", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal netUsageQuantity = BigDecimal.ZERO;

    @Column(name = "included_allowance", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal includedAllowance = BigDecimal.ZERO;

    @Column(name = "rollover_applied", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal rolloverApplied = BigDecimal.ZERO;

    @Column(name = "total_effective_allowance", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal totalEffectiveAllowance = BigDecimal.ZERO;

    @Column(name = "unused_allowance", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal unusedAllowance = BigDecimal.ZERO;

    @Column(name = "overage_quantity", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal overageQuantity = BigDecimal.ZERO;

    @Column(name = "is_overage_billed", nullable = false)
    @Builder.Default
    private Boolean isOverageBilled = false;

    @Column(name = "recalculation_count", nullable = false)
    @Builder.Default
    private Integer recalculationCount = 0;

    @Column(name = "idempotency_key", length = 200)
    private String idempotencyKey;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "closed_by", length = 100)
    private String closedBy;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;
}
