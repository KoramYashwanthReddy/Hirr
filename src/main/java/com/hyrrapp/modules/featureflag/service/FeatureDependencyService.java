package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.DependencyStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface FeatureDependencyService {

    FeatureDependencyResponse createDependency(CreateFeatureDependencyRequest request, Long actorId, String actorEmail);

    FeatureDependencyResponse updateDependency(Long dependencyId, UpdateFeatureDependencyRequest request, Long actorId, String actorEmail);

    FeatureDependencyResponse deactivateDependency(Long dependencyId, Long actorId, String actorEmail);

    void deleteDependency(Long dependencyId, Long actorId, String actorEmail);

    FeatureDependencyResponse getDependencyById(Long dependencyId);

    PageResponse<FeatureDependencyResponse> getDependencies(
            Long dependentFlagId,
            Long requiredFlagId,
            DependencyStatus status,
            String search,
            Pageable pageable
    );

    List<FeatureDependencyResponse> getDependenciesForFeature(Long featureFlagId);

    List<FeatureDependencyResponse> getDependentsForFeature(Long featureFlagId);

    DependencyValidationResult validateDependency(Long dependentFlagId, Long requiredFlagId);

    FeatureDependencyStatsResponse getDependencyStats();

    List<FeatureDependencyHistoryResponse> getDependencyHistory(Long dependencyId);

    DependencyEvaluationPreviewResponse previewDependencyEvaluation(Long featureFlagId);
}
