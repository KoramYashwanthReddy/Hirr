package com.hyrrapp.modules.billing.catalog.dto;

import com.hyrrapp.modules.billing.catalog.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureRegistrationRequest {

    @NotBlank(message = "Feature key is required")
    @Pattern(regexp = "^[A-Za-z0-9_]+([\\._-][A-Za-z0-9_]+)*$", message = "Feature key must be alphanumeric with dots, underscores, or hyphens (e.g., APPLICATION_PIPELINE or candidate.applications.submission)")
    @Size(max = 120, message = "Feature key must not exceed 120 characters")
    private String featureKey;

    @NotBlank(message = "Display name is required")
    @Size(max = 200, message = "Display name must not exceed 200 characters")
    private String displayName;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @NotNull(message = "Category is required")
    private FeatureCategory category;

    @NotNull(message = "Classification is required")
    private FeatureClassification classification;

    @NotNull(message = "Entitlement type is required")
    private EntitlementType entitlementType;

    @NotNull(message = "Audience is required")
    private FeatureAudience audience;

    private String configSchemaJson;

    private String defaultConfigJson;

    private String supportedPlansJson;

    private String dependenciesJson;

    private String incompatibilitiesJson;

    private java.util.List<String> incompatibilities;

    @Size(max = 100, message = "Usage metric key must not exceed 100 characters")
    private String usageMetricKey;

    private Boolean isMandatory;

    private Integer schemaVersion;

    private FeatureStatus status;
}

