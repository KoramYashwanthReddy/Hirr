package com.hyrrapp.modules.billing.usage;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_usage_reconciliation_logs", indexes = {
        @Index(name = "idx_usage_reconciliation_acc", columnList = "billing_account_id, status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageReconciliationLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "metric_key", nullable = false, length = 100)
    private String metricKey;

    @Column(name = "period_summary_id")
    private Long periodSummaryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "discrepancy_type", nullable = false, length = 50)
    private ReconciliationDiscrepancyType discrepancyType;

    @Column(name = "expected_quantity", precision = 18, scale = 4)
    private BigDecimal expectedQuantity;

    @Column(name = "actual_quantity", precision = 18, scale = 4)
    private BigDecimal actualQuantity;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "DETECTED";

    @Column(name = "action_taken", length = 500)
    private String actionTaken;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
