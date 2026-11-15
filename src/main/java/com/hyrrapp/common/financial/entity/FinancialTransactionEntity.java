package com.hyrrapp.common.financial.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_financial_transactions")
public class FinancialTransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_reference", nullable = false, unique = true, length = 64)
    private String transactionReference;

    @Column(name = "business_operation_id", nullable = false, length = 64)
    private String businessOperationId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "subscription_reference", length = 64)
    private String subscriptionReference;

    @Column(name = "provider", nullable = false, length = 64)
    @Builder.Default
    private String provider = "RAZORPAY";

    @Column(name = "provider_order_id", length = 128)
    private String providerOrderId;

    @Column(name = "provider_payment_id", length = 128)
    private String providerPaymentId;

    @Column(name = "amount", nullable = false, precision = 14, scale = 4)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "transaction_type", nullable = false, length = 32)
    @Builder.Default
    private String transactionType = "PAYMENT";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "CREATED";

    @Column(name = "reconciliation_status", nullable = false, length = 32)
    @Builder.Default
    private String reconciliationStatus = "PENDING";

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "refunded_amount", nullable = false, precision = 14, scale = 4)
    @Builder.Default
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "entitlement_applied", nullable = false)
    @Builder.Default
    private Boolean entitlementApplied = false;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;
}

