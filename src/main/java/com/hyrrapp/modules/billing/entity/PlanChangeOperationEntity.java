package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_plan_change_operations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_plan_change_op_key", columnNames = {"operation_key"})
        },
        indexes = {
                @Index(name = "idx_plan_change_sub", columnList = "subscription_id"),
                @Index(name = "idx_plan_change_status", columnList = "status"),
                @Index(name = "idx_plan_change_account", columnList = "billing_account_id"),
                @Index(name = "idx_plan_change_idempotency", columnList = "idempotency_key")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanChangeOperationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "operation_key", nullable = false, unique = true, length = 100)
    private String operationKey;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "previous_plan_id", nullable = false)
    private Long previousPlanId;

    @Column(name = "previous_plan_version_id")
    private Long previousPlanVersionId;

    @Column(name = "target_plan_id", nullable = false)
    private Long targetPlanId;

    @Column(name = "target_plan_version_id")
    private Long targetPlanVersionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "change_type", nullable = false, length = 40)
    private PlanChangeType changeType;

    @Enumerated(EnumType.STRING)
    @Column(name = "change_timing", nullable = false, length = 40)
    private PlanChangeTiming changeTiming;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    @Builder.Default
    private PlanChangeStatus status = PlanChangeStatus.REQUESTED;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "previous_plan_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal previousPlanPrice;

    @Column(name = "target_plan_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal targetPlanPrice;

    @Column(name = "prorated_unused_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal proratedUnusedAmount = BigDecimal.ZERO;

    @Column(name = "prorated_charge_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal proratedChargeAmount = BigDecimal.ZERO;

    @Column(name = "net_amount_due", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal netAmountDue = BigDecimal.ZERO;

    @Column(name = "credit_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal creditAmount = BigDecimal.ZERO;

    @Column(name = "period_start_snapshot")
    private LocalDateTime periodStartSnapshot;

    @Column(name = "period_end_snapshot")
    private LocalDateTime periodEndSnapshot;

    @Column(name = "effective_date", nullable = false)
    private LocalDateTime effectiveDate;

    @Column(name = "provider_payment_id", length = 100)
    private String providerPaymentId;

    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "initiated_by", length = 150)
    private String initiatedBy;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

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
        if (status == null) {
            status = PlanChangeStatus.REQUESTED;
        }
        if (proratedUnusedAmount == null) proratedUnusedAmount = BigDecimal.ZERO;
        if (proratedChargeAmount == null) proratedChargeAmount = BigDecimal.ZERO;
        if (netAmountDue == null) netAmountDue = BigDecimal.ZERO;
        if (creditAmount == null) creditAmount = BigDecimal.ZERO;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
