package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionInspectionResponse {
    private Long subscriptionId;
    private Long companyId;
    private Long userId;
    private Long billingAccountId;
    private String subscriberType;
    private Long planId;
    private String planName;
    private String planCode;
    private Integer planVersion;
    private String status;
    private String paymentStatus;
    private String billingInterval;
    private BigDecimal currentPrice;
    private String currency;
    private LocalDateTime startDate;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime renewalDate;
    private LocalDateTime cancellationEffectiveDate;
    private LocalDateTime gracePeriodEndDate;
    private Boolean autoRenew;
    private String effectiveStatus;
    private String effectiveStatusExplanation;
    private boolean hasPendingPlanChange;
    private String pendingPlanChangeRef;
    private String pendingTargetPlanName;
    private List<FeatureEntitlementDto> entitlements;
    private List<FeatureEntitlementDto> effectiveFeatures;
    private Integer activeDiscrepanciesCount;
    private List<SubscriptionDiscrepancyResponse> activeDiscrepancies;
    private LocalDateTime lastReconciledAt;
    private LocalDateTime calculatedAt;
}
