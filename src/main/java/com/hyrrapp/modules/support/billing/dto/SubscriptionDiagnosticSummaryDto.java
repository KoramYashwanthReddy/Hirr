package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionDiagnosticSummaryDto {
    private Long subscriptionId;
    private String status;
    private Long planId;
    private String planName;
    private String planCode;
    private Long userId;
    private Long companyId;
    private Long billingAccountId;
    private String billingInterval;
    private LocalDateTime startDate;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime renewalDate;
    private LocalDateTime canceledAt;
    private Boolean autoRenew;
    private Boolean hasEntitlementMismatch;
    private String mismatchReason;
    private List<String> effectiveEntitlements;
    private List<String> diagnosticObservations;
}

