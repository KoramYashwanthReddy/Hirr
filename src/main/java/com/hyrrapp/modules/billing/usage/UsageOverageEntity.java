package com.hyrrapp.modules.billing.usage;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_usage_overages", indexes = {
        @Index(name = "idx_usage_overage_acc_status", columnList = "billing_account_id, status")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uq_usage_overage_summary", columnNames = {"period_summary_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageOverageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "period_summary_id")
    private Long periodSummaryId;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "metric_key", nullable = false, length = 100)
    private String metricKey;

    @Column(name = "overage_quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal overageQuantity;

    @Column(name = "billable_quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal billableQuantity;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 4)
    private BigDecimal unitPrice;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "total_charge", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalCharge;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private OverageStatus status = OverageStatus.CALCULATED;

    @Column(name = "approved_by", length = 100)
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "invoice_line_id")
    private Long invoiceLineId;

    @Column(length = 500)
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
