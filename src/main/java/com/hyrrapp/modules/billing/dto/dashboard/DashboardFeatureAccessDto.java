package com.hyrrapp.modules.billing.dto.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardFeatureAccessDto {
    private String featureCode;
    private String featureName;
    private String category;
    private String effectiveAccessState;
    private String accessReason;
    private Long numericLimit;
    private Long currentUsage;
    private boolean isIncludedInPlan;
    private boolean requiresUpgrade;
    private boolean requiresAdmin;
}
