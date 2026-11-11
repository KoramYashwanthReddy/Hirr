package com.hyrrapp.modules.billing.entity;

import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_addon_products", indexes = {
        @Index(name = "idx_addon_code", columnList = "code", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddonProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(nullable = false, unique = true, length = 100)
    private String code;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PlanAudience audience;

    @Column(length = 50)
    private String category;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private BillingInterval billingType = BillingInterval.ONE_TIME;

    @Column(name = "quantity_units")
    @Builder.Default
    private Integer quantityUnits = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private PlanStatus status = PlanStatus.ACTIVE;

    @Column(name = "feature_code", length = 100)
    private String featureCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "entitlement_value_type", length = 30)
    @Builder.Default
    private EntitlementValueType entitlementValueType = EntitlementValueType.NUMERIC;

    @Column(name = "requires_active_subscription", nullable = false)
    @Builder.Default
    private Boolean requiresActiveSubscription = false;

    @Column(name = "allow_stacking", nullable = false)
    @Builder.Default
    private Boolean allowStacking = true;

    @Column(name = "max_quantity_per_redemption", nullable = false)
    @Builder.Default
    private Integer maxQuantityPerRedemption = 10;

    @Column(name = "default_duration_days")
    private Integer defaultDurationDays;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.requiresActiveSubscription == null) {
            this.requiresActiveSubscription = false;
        }
        if (this.allowStacking == null) {
            this.allowStacking = true;
        }
        if (this.maxQuantityPerRedemption == null) {
            this.maxQuantityPerRedemption = 10;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
