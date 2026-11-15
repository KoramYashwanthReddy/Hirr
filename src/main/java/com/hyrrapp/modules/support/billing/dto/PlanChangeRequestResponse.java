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
public class PlanChangeRequestResponse {
    private Long id;
    private String requestReference;
    private Long subscriptionId;
    private Long billingCaseId;
    private Long companyId;
    private Long userId;
    private Long currentPlanId;
    private String currentPlanName;
    private Long targetPlanId;
    private String targetPlanName;
    private String changeType;
    private String changeTiming;
    private String status;
    private LocalDateTime requestedEffectiveDate;
    private BigDecimal prorationAmount;
    private String currency;
    private String customerReason;
    private String supportNotes;
    private String rejectionReason;
    private String cancellationReason;
    private String requestedById;
    private String requestedByName;
    private String approvedById;
    private String approvedByName;
    private LocalDateTime approvedAt;
    private LocalDateTime appliedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
