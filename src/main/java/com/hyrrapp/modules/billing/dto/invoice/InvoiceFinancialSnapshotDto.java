package com.hyrrapp.modules.billing.dto.invoice;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceFinancialSnapshotDto implements Serializable {
    private static final long serialVersionUID = 1L;

    // 1. Invoice identity
    private Long invoiceId;
    private String invoiceNumber;
    private LocalDateTime issuedAt;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private LocalDateTime dueDate;
    private String currency;
    private String status;
    private String paymentTerms;

    // 2. Seller legal snapshot
    private String sellerLegalName;
    private String sellerTradeName;
    private String sellerAddress;
    private String sellerTaxId;
    private String sellerEmail;
    private String sellerPhone;
    private String sellerJurisdiction;

    // 3. Customer & billing snapshot
    private Long billingAccountId;
    private Long companyId;
    private Long userId;
    private String customerLegalName;
    private String customerEmail;
    private String customerBillingAddress;
    private String customerTaxId;
    private String customerTaxStatus;

    // 4. Line items snapshot
    private List<InvoiceLineSnapshotDto> lineItems;

    // 5. Financial totals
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

    // 6. Lineage and context
    private String billingEventType;
    private String businessEventId;
    private String idempotencyKey;
    private String pricingVersion;
    private String prorationBreakdown;
    private LocalDateTime finalizedAt;
    private String documentHash;
}
