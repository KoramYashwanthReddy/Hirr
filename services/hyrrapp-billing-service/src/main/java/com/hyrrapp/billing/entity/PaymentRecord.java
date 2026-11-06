package com.hyrrapp.billing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "payment_records", indexes = {
        @Index(name = "idx_payment_company", columnList = "company_id"),
        @Index(name = "idx_payment_idempotency", columnList = "idempotency_key", unique = true),
        @Index(name = "idx_payment_provider_transaction", columnList = "gateway_provider, transaction_id", unique = true)
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false)
    private String transactionId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "amount_inr", nullable = false)
    private int amountInr;

    @Column(name = "gateway_provider", nullable = false)
    private String gatewayProvider;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    public enum Status {
        SUCCESS, FAILED
    }
}
