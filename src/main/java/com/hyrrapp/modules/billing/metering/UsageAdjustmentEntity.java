package com.hyrrapp.modules.billing.metering;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_usage_adjustments",
        indexes = {
                @Index(name = "idx_usage_adj_account", columnList = "billing_account_id, created_at DESC"),
                @Index(name = "idx_usage_adj_record", columnList = "original_record_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageAdjustmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "original_record_id")
    private Long originalRecordId;

    @Column(name = "metric_key", nullable = false, length = 100)
    private String metricKey;

    @Column(name = "adjustment_quantity", nullable = false, precision = 18, scale = 4)
    private BigDecimal adjustmentQuantity;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "adjusted_by_email", nullable = false, length = 150)
    private String adjustedByEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private UsageAdjustmentStatus status = UsageAdjustmentStatus.APPLIED;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (status == null) status = UsageAdjustmentStatus.APPLIED;
    }
}
