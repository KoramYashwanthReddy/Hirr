package com.hyrrapp.modules.billing.usage;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_overage_policies", indexes = {
        @Index(name = "idx_overage_policy_metric", columnList = "metric_key, status"),
        @Index(name = "idx_overage_policy_plan", columnList = "plan_id, metric_key"),
        @Index(name = "idx_overage_policy_acc", columnList = "billing_account_id, metric_key")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OveragePolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "metric_key", nullable = false, length = 100)
    private String metricKey;

    @Column(name = "plan_id")
    private Long planId;

    @Column(name = "plan_code", length = 100)
    private String planCode;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "is_overage_enabled", nullable = false)
    @Builder.Default
    private Boolean isOverageEnabled = false;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 4)
    @Builder.Default
    private BigDecimal unitPrice = BigDecimal.ZERO;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "pricing_unit", nullable = false, length = 50)
    @Builder.Default
    private String pricingUnit = "unit";

    @Column(name = "rounding_mode", nullable = false, length = 30)
    @Builder.Default
    private String roundingMode = "HALF_UP";

    @Column(name = "min_billable_quantity", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal minBillableQuantity = BigDecimal.ONE;

    @Column(name = "max_charge_cap", precision = 12, scale = 2)
    private BigDecimal maxChargeCap;

    @Column(name = "requires_admin_approval", nullable = false)
    @Builder.Default
    private Boolean requiresAdminApproval = false;

    @Column(name = "requires_customer_authorization", nullable = false)
    @Builder.Default
    private Boolean requiresCustomerAuthorization = false;

    @Column(name = "rollover_enabled", nullable = false)
    @Builder.Default
    private Boolean rolloverEnabled = false;

    @Column(name = "max_rollover_quantity", nullable = false, precision = 18, scale = 4)
    @Builder.Default
    private BigDecimal maxRolloverQuantity = BigDecimal.ZERO;

    @Column(name = "rollover_expiry_periods", nullable = false)
    @Builder.Default
    private Integer rolloverExpiryPeriods = 1;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "ACTIVE";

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
