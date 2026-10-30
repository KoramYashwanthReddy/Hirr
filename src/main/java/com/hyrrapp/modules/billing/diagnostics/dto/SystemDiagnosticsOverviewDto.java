package com.hyrrapp.modules.billing.diagnostics.dto;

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
public class SystemDiagnosticsOverviewDto {

    // Plan & Catalog Statistics
    private long totalPlans;
    private long activePlans;
    private long deprecatedPlans;
    private long retiredPlans;

    private long totalRegisteredFeatures;
    private long mandatoryFeaturesCount;
    private long subscriptionControlledFeaturesCount;

    // Subscription & Versioning Health
    private long activeSubscriptions;
    private long trialingSubscriptions;
    private long pastDueSubscriptions;
    private long canceledSubscriptions;

    private long publishedVersionsCount;
    private long draftVersionsCount;
    private long pendingApprovalVersionsCount;

    // Quota & Reconciliation Health
    private long totalReconciliationLogs;
    private long detectedDiscrepancies;
    private long resolvedDiscrepancies;

    @Builder.Default
    private Map<String, Long> activeSubscribersByPlan = new HashMap<>();

    @Builder.Default
    private List<String> healthAlerts = new ArrayList<>();

    // Certification Health Criteria
    private boolean canonicalCatalogVerified;
    private boolean dynamicPlanBuilderVerified;
    private boolean backendEntitlementEnforced;
    private boolean versioningGovernanceVerified;
    private boolean concurrencyProtectionVerified;
    private boolean authoritativeUsageReconciled;
    private boolean tenantIsolationVerified;

    private String certificationStatus; // "GO", "CONDITIONAL_GO", "NO_GO"
    private String certificationDecisionSummary;
    private LocalDateTime generatedAt;
}

