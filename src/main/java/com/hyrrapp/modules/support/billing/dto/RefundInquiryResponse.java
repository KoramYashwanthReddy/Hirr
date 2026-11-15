package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundInquiryResponse {
    private Long id;
    private String inquiryReference;
    private Long caseId;
    private Long transactionId;
    private String transactionNo;
    private BigDecimal requestedAmount;
    private String currency;
    private String refundReason;
    private String customerJustification;
    private String inquiryStatus;
    private Boolean eligibilityCheckPassed;
    private String eligibilityNotes;
    private String financialEscalationReference;
    private String financialApproverId;
    private String financialApproverName;
    private Long billingRefundId;
    private String billingRefundNo;
    private String createdById;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

