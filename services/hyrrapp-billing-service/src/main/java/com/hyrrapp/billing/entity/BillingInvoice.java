package com.hyrrapp.billing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_invoices", indexes = {
        @Index(name = "idx_invoice_company", columnList = "company_id"),
        @Index(name = "idx_invoice_number", columnList = "invoice_number", unique = true)
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingInvoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_number", nullable = false, unique = true)
    private String invoiceNumber;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "amount_inr", nullable = false)
    private int amountInr;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "receipt_url")
    private String receiptUrl;

    public enum Status {
        PAID, PENDING, REFUNDED
    }
}
