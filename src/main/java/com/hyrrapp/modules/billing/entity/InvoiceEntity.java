package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "billing_invoices", indexes = {
        @Index(name = "idx_invoice_no", columnList = "invoice_number", unique = true),
        @Index(name = "idx_invoice_status", columnList = "status"),
        @Index(name = "idx_invoice_billing_account", columnList = "billing_account_id"),
        @Index(name = "uk_invoice_event", columnList = "billing_event_type, business_event_id", unique = true),
        @Index(name = "uk_invoice_idempotency", columnList = "idempotency_key", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 100)
    private String invoiceNumber;

    @Column(name = "billing_account_id")
    private Long billingAccountId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "billing_event_type", length = 100)
    private String billingEventType;

    @Column(name = "business_event_id", length = 128)
    private String businessEventId;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "customer_name", nullable = false, length = 150)
    private String customerName;

    @Column(name = "customer_email", nullable = false, length = 150)
    private String customerEmail;

    @Convert(converter = com.hyrrapp.modules.billing.security.protection.EncryptedStringConverter.class)
    @Column(name = "billing_address", length = 500)
    private String billingAddress;

    @Convert(converter = com.hyrrapp.modules.billing.security.protection.EncryptedStringConverter.class)
    @Column(name = "customer_tax_id", length = 255)
    private String customerTaxId;

    @Column(name = "customer_tax_status", length = 50)
    @Builder.Default
    private String customerTaxStatus = "TAXABLE";

    @Column(name = "seller_name", length = 150)
    private String sellerName;

    @Column(name = "seller_legal_name", length = 150)
    private String sellerLegalName;

    @Column(name = "seller_trade_name", length = 150)
    private String sellerTradeName;

    @Column(name = "seller_jurisdiction", length = 50)
    private String sellerJurisdiction;

    @Column(name = "seller_address", length = 500)
    private String sellerAddress;

    @Column(name = "seller_tax_id", length = 100)
    private String sellerTaxId;

    @Column(name = "seller_email", length = 150)
    private String sellerEmail;

    @Column(name = "seller_phone", length = 50)
    private String sellerPhone;

    @Column(name = "additional_charges", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal additionalCharges = BigDecimal.ZERO;

    @Column(name = "invoice_date", nullable = false)
    private LocalDateTime invoiceDate;

    @Column(name = "due_date")
    private LocalDateTime dueDate;

    @Column(name = "period_start")
    private LocalDateTime periodStart;

    @Column(name = "period_end")
    private LocalDateTime periodEnd;

    @Column(name = "payment_terms", length = 100)
    @Builder.Default
    private String paymentTerms = "Due Upon Receipt";

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "taxable_subtotal", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal taxableSubtotal = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "credits_applied", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal creditsApplied = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "amount_paid", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(name = "amount_refunded", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal amountRefunded = BigDecimal.ZERO;

    @Column(name = "amount_due", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal amountDue = BigDecimal.ZERO;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "tax_rate", precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal taxRate = BigDecimal.ZERO;

    @Column(name = "tax_label", length = 50)
    @Builder.Default
    private String taxLabel = "GST";

    @Column(name = "payment_status", nullable = false, length = 30)
    @Builder.Default
    private String paymentStatus = "PAID";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private InvoiceStatus status = InvoiceStatus.ISSUED;

    @Column(name = "line_items_json", columnDefinition = "TEXT")
    private String lineItemsJson;

    @Column(name = "snapshot_json", columnDefinition = "TEXT")
    private String snapshotJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_status", length = 30)
    @Builder.Default
    private InvoiceDocumentStatus documentStatus = InvoiceDocumentStatus.PENDING;

    @Column(name = "document_hash", length = 64)
    private String documentHash;

    @Column(name = "document_generated_at")
    private LocalDateTime documentGeneratedAt;

    @Column(name = "document_generation_error", length = 500)
    private String documentGenerationError;

    @Column(name = "pdf_url", length = 500)
    private String pdfUrl;

    @Column(name = "void_reason", length = 500)
    private String voidReason;

    @Column(name = "voided_at")
    private LocalDateTime voidedAt;

    @Column(name = "voided_by", length = 128)
    private String voidedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "correction_type", length = 50)
    private InvoiceCorrectionType correctionType;

    @Column(name = "corrected_invoice_id")
    private Long correctedInvoiceId;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.invoiceDate == null) this.invoiceDate = LocalDateTime.now();
        if (this.amountDue == null && this.totalAmount != null) {
            BigDecimal paid = this.amountPaid != null ? this.amountPaid : BigDecimal.ZERO;
            this.amountDue = this.totalAmount.subtract(paid).max(BigDecimal.ZERO);
        }
        if (this.taxableSubtotal == null && this.subtotal != null) {
            BigDecimal disc = this.discountAmount != null ? this.discountAmount : BigDecimal.ZERO;
            this.taxableSubtotal = this.subtotal.subtract(disc).max(BigDecimal.ZERO);
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public String getSellerLegalName() {
        return sellerLegalName != null ? sellerLegalName : sellerName;
    }
}
