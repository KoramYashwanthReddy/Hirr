package com.hyrrapp.modules.billing.planbuilder.dto;

import com.hyrrapp.modules.billing.catalog.EntitlementType;
import com.hyrrapp.modules.billing.catalog.FeatureAudience;
import com.hyrrapp.modules.billing.catalog.FeatureCategory;
import com.hyrrapp.modules.billing.catalog.FeatureClassification;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanFeatureConfigurationItemDto {
    private String featureKey;
    private String displayName;
    private String description;
    private FeatureCategory category;
    private EntitlementType entitlementType;
    private FeatureAudience audience;
    private FeatureClassification classification;
    private Boolean isMandatory;
    private Boolean enabled;
    private Long numericLimit;
    private Boolean isUnlimited;
    private String structuredConfigJson;
    private String configSchemaJson;
    private String defaultConfigJson;
    private List<String> dependencies;
    private List<String> incompatibilities;
    private String usageMetricKey;
    private String usageMetricUnit;
}

