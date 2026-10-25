package com.hyrrapp.modules.billing.workspace.dto;

import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entitlement.EntitlementCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkspaceFeatureQuotaDto {
    private String featureCode;
    private String featureName;
    private String description;
    private EntitlementCategory category;
    private PlanAudience audience;
    private boolean entitled;
    private boolean unlimited;
    private Long limit;
    private Long used;
    private Long remaining;
    private String measurementUnit;
    private String period;
    private String status; // NORMAL, NEAR_LIMIT, EXCEEDED, NOT_ENTITLED
    private boolean upgradeRequired;
    private String upgradeUrl;
}
