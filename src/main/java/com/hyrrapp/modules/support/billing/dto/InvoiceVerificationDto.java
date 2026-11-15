package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceVerificationDto {
    private Long invoiceId;
    private String invoiceNumber;
    private String status;
    private String paymentStatus;
    private BigDecimal totalAmount;
    private BigDecimal amountPaid;
    private BigDecimal amountDue;
    private String currency;
    private Long subscriptionId;
    private Long transactionId;
    private Long companyId;
    private Long userId;
    private String customerName;
    private String customerEmail;
    private LocalDateTime invoiceDate;
    private LocalDateTime dueDate;
    private String documentStatus;
    private boolean subscriptionValid;
    private boolean transactionValid;
    private boolean paymentStatusConsistent;
    private boolean hasDocument;
    private List<String> discrepancies;
}

