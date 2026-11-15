package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionDiscrepancyResponse {
    private Long id;
    private String discrepancyReference;
    private Long reconciliationId;
    private Long subscriptionId;
    private Long companyId;
    private Long transactionId;
    private Long billingCaseId;
    private String category;
    private String severity;
    private String status;
    private String expectedState;
    private String observedState;
    private String recommendedAction;
    private String remediationAction;
    private String remediationOutcome;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
