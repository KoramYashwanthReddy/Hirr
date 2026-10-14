package com.hyrrapp.modules.integration.versioning.dto;

import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DependencyImpactDto {
    private String resourceType; // "WORKFLOW", "WEBHOOK", "ALERT_RULE", "ENVIRONMENT_TIER", "PROVIDER_ADAPTER"
    private String resourceId;
    private String resourceName;
    private String relationship;
    private String potentialImpact;
    private ChangeRiskLevel riskLevel;
    private String recommendedAction;
}
