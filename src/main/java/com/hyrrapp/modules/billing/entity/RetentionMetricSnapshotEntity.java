package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_retention_snapshots", uniqueConstraints = {
        @UniqueConstraint(name = "uq_billing_retention_snapshot", columnNames = {"snapshot_date", "period_type", "cohort_type"})
}, indexes = {
        @Index(name = "idx_billing_ret_snapshot_date", columnList = "snapshot_date, period_type"),
        @Index(name = "idx_billing_ret_snapshot_cohort", columnList = "cohort_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RetentionMetricSnapshotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "period_type", nullable = false, length = 30)
    private String periodType;

    @Column(name = "cohort_type", nullable = false, length = 30)
    private String cohortType;

    @Column(name = "customer_churn_rate", nullable = false, precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal customerChurnRate = BigDecimal.ZERO;

    @Column(name = "subscription_churn_rate", nullable = false, precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal subscriptionChurnRate = BigDecimal.ZERO;

    @Column(name = "customer_retention_rate", nullable = false, precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal customerRetentionRate = BigDecimal.ZERO;

    @Column(name = "subscription_retention_rate", nullable = false, precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal subscriptionRetentionRate = BigDecimal.ZERO;

    @Column(name = "gross_revenue_churn_rate", nullable = false, precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal grossRevenueChurnRate = BigDecimal.ZERO;

    @Column(name = "net_revenue_retention_rate", nullable = false, precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal netRevenueRetentionRate = new BigDecimal("100.0000");

    @Column(name = "renewal_success_rate", nullable = false, precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal renewalSuccessRate = BigDecimal.ZERO;

    @Column(name = "trial_conversion_rate", nullable = false, precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal trialConversionRate = BigDecimal.ZERO;

    @Column(name = "reactivation_rate", nullable = false, precision = 7, scale = 4)
    @Builder.Default
    private BigDecimal reactivationRate = BigDecimal.ZERO;

    @Column(name = "churned_mrr", nullable = false, precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal churnedMrr = BigDecimal.ZERO;

    @Column(name = "total_starting_customers", nullable = false)
    @Builder.Default
    private long totalStartingCustomers = 0L;

    @Column(name = "total_lost_customers", nullable = false)
    @Builder.Default
    private long totalLostCustomers = 0L;

    @Column(name = "total_renewals_due", nullable = false)
    @Builder.Default
    private long totalRenewalsDue = 0L;

    @Column(name = "total_renewals_succeeded", nullable = false)
    @Builder.Default
    private long totalRenewalsSucceeded = 0L;

    @Column(name = "total_renewals_failed", nullable = false)
    @Builder.Default
    private long totalRenewalsFailed = 0L;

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
