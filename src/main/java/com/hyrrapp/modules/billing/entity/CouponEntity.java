package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_coupons",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_coupon_code", columnNames = {"code"})
        },
        indexes = {
                @Index(name = "idx_coupon_code", columnList = "code"),
                @Index(name = "idx_coupon_status", columnList = "status"),
                @Index(name = "idx_coupon_validity", columnList = "valid_from, valid_until")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CouponEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 30)
    private DiscountType discountType;

    @Column(name = "discount_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountValue;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "max_discount_amount", precision = 12, scale = 2)
    private BigDecimal maxDiscountAmount;

    @Column(name = "min_purchase_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal minPurchaseAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private CouponStatus status = CouponStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private CouponDuration duration = CouponDuration.ONCE;

    @Column(name = "duration_in_months")
    private Integer durationInMonths;

    @Column(name = "global_redemption_limit")
    private Integer globalRedemptionLimit;

    @Column(name = "redemption_count", nullable = false)
    @Builder.Default
    private Integer redemptionCount = 0;

    @Column(name = "per_customer_redemption_limit", nullable = false)
    @Builder.Default
    private Integer perCustomerRedemptionLimit = 1;

    /**
     * Comma-separated list of applicable plan IDs, or null/empty if applicable to all plans.
     */
    @Column(name = "applicable_plan_ids", length = 255)
    private String applicablePlanIds;

    @Enumerated(EnumType.STRING)
    @Column(name = "applicable_interval", length = 30)
    private BillingInterval applicableInterval;

    @Enumerated(EnumType.STRING)
    @Column(name = "applicable_audience", length = 30)
    private PlanAudience applicableAudience;

    @Column(name = "first_time_customer_only", nullable = false)
    @Builder.Default
    private Boolean firstTimeCustomerOnly = false;

    @Column(name = "valid_from")
    private LocalDateTime validFrom;

    @Column(name = "valid_until")
    private LocalDateTime validUntil;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (currency == null || currency.isBlank()) {
            currency = "INR";
        }
        if (minPurchaseAmount == null) {
            minPurchaseAmount = BigDecimal.ZERO;
        }
        if (status == null) {
            status = CouponStatus.DRAFT;
        }
        if (duration == null) {
            duration = CouponDuration.ONCE;
        }
        if (redemptionCount == null) {
            redemptionCount = 0;
        }
        if (perCustomerRedemptionLimit == null) {
            perCustomerRedemptionLimit = 1;
        }
        if (firstTimeCustomerOnly == null) {
            firstTimeCustomerOnly = false;
        }
        if (code != null) {
            code = code.trim().toUpperCase();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
        if (code != null) {
            code = code.trim().toUpperCase();
        }
    }
}
