package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceInvestigationDto {
    private Long invoiceId;
    private String invoiceNumber;
    private Long billingAccountId;
    private Long subscriptionId;
    private Long transactionId;
    private Long companyId;
    private Long userId;
    private BigDecimal subtotal;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private String currency;
    private String status;
    private String paymentStatus;
    private LocalDateTime invoiceDate;
    private LocalDateTime dueDate;
    private LocalDateTime paidAt;
    private String downloadUrl;
}

