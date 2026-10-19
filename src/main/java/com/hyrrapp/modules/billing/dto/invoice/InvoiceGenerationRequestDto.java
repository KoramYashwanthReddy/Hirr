package com.hyrrapp.modules.billing.dto.invoice;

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
public class InvoiceGenerationRequestDto {
    private Long billingAccountId;
    private Long companyId;
    private Long userId;

    private String billingEventType;
    private String businessEventId;
    private String idempotencyKey;

    private Long transactionId;
    private Long subscriptionId;

    private String customerName;
    private String customerEmail;
    private String billingAddress;
    private String customerTaxId;
    private String customerTaxStatus;

    private String currency;
    private String paymentTerms;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private LocalDateTime dueDate;

    private List<InvoiceLineRequestDto> lines;

    private BigDecimal discountAmount;
    private BigDecimal creditsApplied;
    private BigDecimal additionalCharges;

    @Builder.Default
    private boolean autoFinalize = true;

    @Builder.Default
    private boolean generatePdf = true;
}
