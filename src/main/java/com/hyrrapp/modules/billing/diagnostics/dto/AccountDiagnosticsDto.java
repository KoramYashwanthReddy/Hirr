package com.hyrrapp.modules.billing.diagnostics.dto;

import com.hyrrapp.modules.billing.entity.BillingAccountType;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccountDiagnosticsDto {

    private Long billingAccountId;
    private BillingAccountType accountType;
    private Long userId;
    private Long companyId;
    private String ownerEmail;

    // Subscription Context
    private Long subscriptionId;
    private SubscriptionStatus subscriptionStatus;
    private Long planId;
    private String planCode;
    private String planName;
    private Long planVersionId;
    private Integer planVersionNumber;
    private boolean isEligibleForPaidFeatures;

    // Authoritative Live Usage vs Configured Limits
    @Builder.Default
    private Map<String, Long> authoritativeUsage = new HashMap<>();

    @Builder.Default
    private Map<String, Long> configuredLimits = new HashMap<>();

    @Builder.Default
    private Map<String, Long> remainingAllowances = new HashMap<>();

    @Builder.Default
    private Map<String, Boolean> featuresIncluded = new HashMap<>();

    // Health & Reconciliation
    private boolean hasDiscrepancies;

    @Builder.Default
    private List<String> activeDiscrepancies = new ArrayList<>();

    @Builder.Default
    private List<String> recentDenialReasons = new ArrayList<>();

    private LocalDateTime evaluatedAt;
}

