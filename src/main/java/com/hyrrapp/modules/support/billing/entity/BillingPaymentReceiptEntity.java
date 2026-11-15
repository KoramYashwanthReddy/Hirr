package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_payment_receipts", indexes = {
        @Index(name = "idx_bpr_receipt_number", columnList = "receipt_number", unique = true),
        @Index(name = "idx_bpr_transaction_id", columnList = "transaction_id"),
        @Index(name = "idx_bpr_invoice_id", columnList = "invoice_id"),
        @Index(name = "idx_bpr_subscription_id", columnList = "subscription_id"),
        @Index(name = "idx_bpr_customer_id", columnList = "customer_id"),
        @Index(name = "idx_bpr_status", columnList = "status"),
        @Index(name = "idx_bpr_issued_at", columnList = "issued_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingPaymentReceiptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "receipt_number", nullable = false, unique = true, length = 100)
    private String receiptNumber;

    @Column(name = "transaction_id", nullable = false)
    private Long transactionId;

    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "customer_type", nullable = false, length = 30)
    @Builder.Default
    private String customerType = "INDIVIDUAL";

    @Column(name = "customer_name", length = 150)
    private String customerName;

    @Column(name = "customer_email", length = 150)
    private String customerEmail;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "payment_method_masked", length = 64)
    @Builder.Default
    private String paymentMethodMasked = "****-****-****-1234";

    @Column(name = "payment_provider", length = 50)
    @Builder.Default
    private String paymentProvider = "RAZORPAY";

    @Column(name = "provider_payment_id", length = 100)
    private String providerPaymentId;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String status = "ISSUED";

    @Column(name = "storage_reference", length = 500)
    private String storageReference;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "created_by", length = 100)
    @Builder.Default
    private String createdBy = "SYSTEM";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.issuedAt == null) {
            this.issuedAt = LocalDateTime.now();
        }
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

