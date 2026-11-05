package com.hyrrapp.modules.billing.catalog.dto;

import com.hyrrapp.modules.billing.catalog.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureCatalogDto {
    private Long id;
    private String featureKey;
    private String displayName;
    private String description;
    private FeatureCategory category;
    private FeatureClassification classification;
    private EntitlementType entitlementType;
    private FeatureAudience audience;
    private String configSchemaJson;
    private String defaultConfigJson;
    private String supportedPlansJson;
    private String dependenciesJson;
    private List<String> dependencies;
    private String incompatibilitiesJson;
    private List<String> incompatibilities;
    private String usageMetricKey;
    private String usageMetricDisplayName;
    private String usageMetricUnit;
    private Boolean isMandatory;
    private Integer schemaVersion;
    private FeatureStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

