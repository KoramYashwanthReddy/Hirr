package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundRequestResponse {
    private Long id;
    private String refundRequestReference;
    private Long transactionId;
    private Long billingCaseId;
    private Long subscriptionId;
    private Long invoiceId;
    private Long customerId;
    private String customerType;
    private String customerName;
    private String customerEmail;
    private String category;
    private String customerReason;
    private String internalNotes;
    private BigDecimal requestedAmount;
    private BigDecimal approvedAmount;
    private String currency;
    private String status;
    private String eligibilityOutcome;
    private String eligibilityReasons;
    private Long approvalPolicyId;
    private String approvalPolicyCode;
    private Integer requiredApprovalLevels;
    private Integer currentApprovalLevel;
    private String rejectionReason;
    private String cancellationReason;
    private String requestedByUserId;
    private String requestedByUserName;
    private String assignedSpecialistId;
    private String assignedSpecialistName;
    private Long financialRefundId;
    private String providerRefundId;
    private String executedBy;
    private LocalDateTime executedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
