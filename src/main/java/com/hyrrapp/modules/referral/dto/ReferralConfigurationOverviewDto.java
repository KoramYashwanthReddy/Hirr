package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Overview telemetry and architecture posture DTO for Module 08:
 * Referral Configuration Management & Feature Flag Framework.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralConfigurationOverviewDto {

    private String moduleId;
    private String moduleName;
    private String status;
    private int totalDefinitions;
    private int totalCategories;
    private int totalFeatureFlags;
    private int immutableSettingsCount;
    private long persistedPlatformOverridesCount;
    private long activeCompanyOverridesCount;
    private Long scopedCompanyId;
    private boolean referralSubsystemEnabled;
    private boolean maintenanceModeActive;
    private boolean cacheConsistencyActive;
    private boolean optimisticLockingEnforced;
    private boolean auditIntegrationActive;
    private Map<String, Integer> definitionsByCategory;
    private List<String> precedenceOrder;
    private List<String> featureFlagPrecedenceOrder;
    private List<String> cacheAndFailurePolicies;
    private LocalDateTime evaluatedAt;
}

