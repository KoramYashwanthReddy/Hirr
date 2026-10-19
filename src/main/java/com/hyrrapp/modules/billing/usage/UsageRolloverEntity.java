package com.hyrrapp.modules.billing.usage;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_usage_rollovers", indexes = {
        @Index(name = "idx_usage_rollover_lookup", columnList = "billing_account_id, metric_key, status, expires_at")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uq_usage_rollover_source", columnNames = {"billing_account_id", "metric_key", "source_period_start", "source_period_end"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageRolloverEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "metric_key", nullable = false, length = 100)
    private String metricKey;

    @Column(name = "source_period_start", nullable = false)
    private LocalDateTime sourcePeriodStart;

    @Column(name = "source_period_end", nullable = false)
    private LocalDateTime sourcePeriodEnd;

    @Column(name = "target_period_start", nullable = false)
    private LocalDateTime targetPeriodStart;

    @Column(name = "target_period_end", nullable = false)
    private LocalDateTime targetPeriodEnd;

    @Column(name = "rollover_quantity_granted", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal rolloverQuantityGranted = BigDecimal.ZERO;

    @Column(name = "rollover_quantity_consumed", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal rolloverQuantityConsumed = BigDecimal.ZERO;

    @Column(name = "rollover_quantity_expired", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal rolloverQuantityExpired = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private RolloverStatus status = RolloverStatus.ACTIVE;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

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

    public BigDecimal getRemainingQuantity() {
        BigDecimal granted = rolloverQuantityGranted != null ? rolloverQuantityGranted : BigDecimal.ZERO;
        BigDecimal consumed = rolloverQuantityConsumed != null ? rolloverQuantityConsumed : BigDecimal.ZERO;
        BigDecimal expired = rolloverQuantityExpired != null ? rolloverQuantityExpired : BigDecimal.ZERO;
        BigDecimal rem = granted.subtract(consumed).subtract(expired);
        return rem.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : rem;
    }
}
