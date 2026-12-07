package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_checkout_sessions", indexes = {
        @Index(name = "idx_chk_reference", columnList = "checkout_reference", unique = true),
        @Index(name = "idx_chk_billing_account", columnList = "billing_account_id"),
        @Index(name = "idx_chk_user_id", columnList = "user_id"),
        @Index(name = "idx_chk_company_id", columnList = "company_id"),
        @Index(name = "idx_chk_status", columnList = "status"),
        @Index(name = "idx_chk_provider_order", columnList = "provider_order_id"),
        @Index(name = "uk_chk_account_idempotency", columnList = "billing_account_id, idempotency_key", unique = true),
        @Index(name = "idx_chk_expires", columnList = "status, expires_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutSessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "checkout_reference", nullable = false, unique = true, length = 100)
    private String checkoutReference;

    @Column(name = "billing_account_id", nullable = false)
    private Long billingAccountId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 50)
    private CheckoutOperationType operationType;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(name = "plan_version_id")
    private Long planVersionId;

    @Column(name = "plan_code", nullable = false, length = 100)
    private String planCode;

    @Column(name = "plan_name", nullable = false, length = 150)
    private String planName;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_interval", nullable = false, length = 30)
    private BillingInterval billingInterval;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private CheckoutStatus status;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "base_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal baseAmount;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "proration_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal prorationAmount;

    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "payable_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal payableAmount;

    @Column(name = "coupon_code", length = 50)
    private String couponCode;

    @Column(name = "pricing_snapshot_json", columnDefinition = "TEXT")
    private String pricingSnapshotJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 50)
    private PaymentProviderType provider;

    @Column(name = "provider_order_id", length = 150)
    private String providerOrderId;

    @Column(name = "payment_transaction_id")
    private Long paymentTransactionId;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "failure_category", length = 64)
    private String failureCategory;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "client_ip", length = 64)
    private String clientIp;

    @Column(name = "user_agent", length = 500)
    private String userAgent;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @Version
    @Column(name = "version")
    @Builder.Default
    private Long version = 0L;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (status == null) {
            status = CheckoutStatus.CREATED;
        }
        if (discountAmount == null) {
            discountAmount = BigDecimal.ZERO;
        }
        if (prorationAmount == null) {
            prorationAmount = BigDecimal.ZERO;
        }
        if (taxAmount == null) {
            taxAmount = BigDecimal.ZERO;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
