package com.hyrrapp.modules.billing.catalog;

import com.hyrrapp.modules.billing.catalog.dto.*;

import java.util.List;

public interface SubscriptionFeatureCatalogService {

    List<FeatureCatalogDto> listFeatures(
            FeatureCategory category,
            FeatureAudience audience,
            FeatureClassification classification,
            FeatureStatus status,
            String searchTerm
    );

    FeatureCatalogDto getFeatureByKey(String featureKey);

    boolean exists(String featureKey);

    FeatureCatalogDto registerOrUpdateFeature(FeatureRegistrationRequest request);

    FeatureCatalogDto updateFeatureStatus(String featureKey, FeatureStatus newStatus);

    void deleteFeature(String featureKey);

    FeatureValidationResultDto validateFeatureConfiguration(String featureKey, String candidateConfigJson);

    List<UsageMetricDefinitionDto> listUsageMetrics();

    UsageMetricDefinitionDto getUsageMetric(String metricKey);

    RegistryDiagnosticsDto runDiagnostics();
}

