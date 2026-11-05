package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_payment_allocations",
        indexes = {
                @Index(name = "idx_alloc_ref", columnList = "allocation_reference", unique = true),
                @Index(name = "idx_alloc_tx", columnList = "transaction_id"),
                @Index(name = "idx_alloc_inv", columnList = "invoice_id"),
                @Index(name = "idx_alloc_account", columnList = "billing_account_id"),
                @Index(name = "idx_alloc_idemp", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentAllocationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "allocation_reference", nullable = false, unique = true, length = 100)
    private String allocationReference;

    @Column(name = "transaction_id", nullable = false)
    private Long transactionId;

    @Column(name = "invoice_id", nullable = false)
    private Long invoiceId;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "allocated_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal allocatedAmount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "idempotency_key", unique = true, length = 150)
    private String idempotencyKey;

    @Column(name = "allocated_at", nullable = false)
    private LocalDateTime allocatedAt;

    @Column(name = "allocated_by", nullable = false, length = 150)
    @Builder.Default
    private String allocatedBy = "SYSTEM";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.allocatedAt == null) {
            this.allocatedAt = LocalDateTime.now();
        }
    }
}

