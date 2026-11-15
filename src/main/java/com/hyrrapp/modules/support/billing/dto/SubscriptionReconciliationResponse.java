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
public class SubscriptionReconciliationResponse {
    private Long id;
    private String reconciliationReference;
    private Long subscriptionId;
    private Long companyId;
    private Long userId;
    private Long billingCaseId;
    private String reconciliationMode;
    private String scope;
    private String status;
    private Integer recordsInspected;
    private Integer discrepanciesDetected;
    private Integer discrepanciesResolved;
    private String summary;
    private String executedById;
    private String executedByName;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
}
