package com.hyrrapp.governance.service;

import com.hyrrapp.governance.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface FeatureFlagService {

    Page<FeatureFlagDto> listFeatureFlags(String category, String status, String environment, Pageable pageable);

    List<FeatureFlagDto> getAllActiveFlags(String environment);

    FeatureFlagDto getFeatureFlagByKey(String flagKey);

    FeatureFlagDto createFeatureFlag(CreateFeatureFlagRequest request, String actor);

    FeatureFlagDto updateFeatureFlag(String flagKey, UpdateFeatureFlagRequest request, String actor);

    FeatureFlagDto toggleFeatureFlag(String flagKey, boolean enabled, String actor);

    FeatureFlagDto updateRolloutPercentage(String flagKey, int percentage, String actor);

    FeatureFlagDto archiveFeatureFlag(String flagKey, String actor);

    FeatureEvaluationResponse evaluateFeature(FeatureEvaluationRequest request);
}
