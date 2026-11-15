package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionRelationshipsDto {
    private Long transactionId;
    private String transactionNo;
    private Long customerId;
    private String customerName;
    private String customerEmail;
    private Long companyId;
    private Long subscriptionId;
    private String subscriptionStatus;
    private String planName;
    private Long invoiceId;
    private String invoiceNumber;
    private String invoiceStatus;
    private Long receiptId;
    private String receiptNumber;
    private String receiptStatus;
    private Long caseId;
    private String caseReference;
    private String caseStatus;
    private int webhookCount;
    private boolean missingSubscription;
    private boolean missingInvoice;
    private boolean missingReceipt;
    private List<String> relationshipDiscrepancies;
}

