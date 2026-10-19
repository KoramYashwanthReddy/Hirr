package com.hyrrapp.modules.billing.dto.invoice;

import com.hyrrapp.modules.billing.entity.InvoiceCorrectionType;
import com.hyrrapp.modules.billing.entity.InvoiceDocumentStatus;
import com.hyrrapp.modules.billing.entity.InvoiceStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceResponseDto {
    private Long id;
    private String invoiceNumber;
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private Long transactionId;
    private Long subscriptionId;

    private String billingEventType;
    private String businessEventId;
    private String idempotencyKey;

    private InvoiceStatus status;
    private String paymentStatus;

    private LocalDateTime invoiceDate;
    private LocalDateTime dueDate;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private String paymentTerms;

    private String currency;
    private BigDecimal subtotal;
    private BigDecimal discountAmount;
    private BigDecimal taxableSubtotal;
    private BigDecimal taxRate;
    private String taxLabel;
    private BigDecimal taxAmount;
    private BigDecimal additionalCharges;
    private BigDecimal creditsApplied;
    private BigDecimal totalAmount;
    private BigDecimal amountPaid;
    private BigDecimal amountRefunded;
    private BigDecimal amountDue;

    // Formatted values for UI
    private String formattedTotal;
    private String formattedPaid;
    private String formattedDue;
    private String formattedRefunded;

    // Customer Info
    private String customerName;
    private String customerEmail;
    private String billingAddress;
    private String customerTaxId;
    private String customerTaxStatus;

    // Seller Info
    private String sellerLegalName;
    private String sellerTaxId;
    private String sellerAddress;

    // Document Info
    private InvoiceDocumentStatus documentStatus;
    private String documentHash;
    private LocalDateTime documentGeneratedAt;
    private String documentGenerationError;
    private String pdfUrl;

    // Audit / Void
    private String voidReason;
    private LocalDateTime voidedAt;
    private String voidedBy;
    private InvoiceCorrectionType correctionType;
    private Long correctedInvoiceId;

    // Line items
    private List<InvoiceLineSnapshotDto> lines;

    // Parsed Snapshot if present
    private InvoiceFinancialSnapshotDto snapshot;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
