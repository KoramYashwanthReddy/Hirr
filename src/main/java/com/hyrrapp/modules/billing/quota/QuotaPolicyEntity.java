package com.hyrrapp.modules.billing.quota;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_quota_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuotaPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "metric_key", nullable = false, length = 100)
    private String metricKey;

    @Column(name = "feature_key", length = 100)
    private String featureKey;

    @Column(name = "plan_id")
    private Long planId;

    @Column(name = "plan_code", length = 100)
    private String planCode;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "limit_type", nullable = false, length = 50)
    @Builder.Default
    private QuotaLimitType limitType = QuotaLimitType.COUNT;

    @Column(name = "limit_quantity", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal limitQuantity = BigDecimal.valueOf(-1);

    @Column(name = "measurement_unit", nullable = false, length = 50)
    private String measurementUnit;

    @Column(name = "billing_period", nullable = false, length = 50)
    @Builder.Default
    private String billingPeriod = "MONTHLY";

    @Enumerated(EnumType.STRING)
    @Column(name = "enforcement_mode", nullable = false, length = 50)
    @Builder.Default
    private QuotaEnforcementMode enforcementMode = QuotaEnforcementMode.HARD_BLOCK;

    @Column(name = "warning_threshold_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal warningThresholdPercent = BigDecimal.valueOf(80.00);

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private QuotaPolicyStatus status = QuotaPolicyStatus.ACTIVE;

    @Column(name = "effective_start")
    private LocalDateTime effectiveStart;

    @Column(name = "effective_end")
    private LocalDateTime effectiveEnd;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isUnlimited() {
        return limitType == QuotaLimitType.UNLIMITED || (limitQuantity != null && limitQuantity.compareTo(BigDecimal.ZERO) < 0);
    }
}
