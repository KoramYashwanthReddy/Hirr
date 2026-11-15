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
public class PaymentDisputeResponse {
    private Long id;
    private String disputeReference;
    private Long transactionId;
    private Long billingCaseId;
    private Long refundRequestId;
    private String category;
    private String status;
    private String priority;
    private String customerStatement;
    private BigDecimal disputedAmount;
    private String currency;
    private String assignedInvestigatorId;
    private String assignedInvestigatorName;
    private String findingsSummary;
    private String resolutionOutcome;
    private String resolutionSummary;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
