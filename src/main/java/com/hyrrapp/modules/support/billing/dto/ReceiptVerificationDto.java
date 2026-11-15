package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReceiptVerificationDto {
    private Long receiptId;
    private String receiptNumber;
    private Long transactionId;
    private String transactionNo;
    private Long invoiceId;
    private String invoiceNumber;
    private Long subscriptionId;
    private Long customerId;
    private String customerName;
    private String customerEmail;
    private BigDecimal amount;
    private String currency;
    private String paymentMethodMasked;
    private String status;
    private LocalDateTime issuedAt;
    private String transactionStatus;
    private boolean transactionValid;
    private boolean amountConsistent;
    private boolean hasDocument;
    private List<String> discrepancies;
}

