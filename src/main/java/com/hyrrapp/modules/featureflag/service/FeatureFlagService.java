package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.featureflag.dto.*;

import java.util.List;

public interface FeatureFlagService {

    FeatureFlagResponse createFeatureFlag(CreateFeatureFlagRequest request, String actorEmail, Long actorId);

    PageResponse<FeatureFlagResponse> getFeatureFlags(
            int page,
            int size,
            String search,
            String category,
            String status,
            Boolean enabled,
            String owner,
            String sortBy,
            String sortDirection
    );

    FeatureFlagResponse getFeatureFlagById(Long id);

    FeatureFlagResponse getFeatureFlagByKey(String flagKey);

    FeatureFlagResponse updateFeatureFlag(Long id, UpdateFeatureFlagRequest request, String actorEmail, Long actorId);

    FeatureFlagResponse updateFeatureFlagStatus(Long id, UpdateFeatureFlagStatusRequest request, String actorEmail, Long actorId);

    FeatureFlagResponse toggleFeatureFlag(Long id, String requestedStatus, String actorEmail, Long actorId);

    FeatureFlagResponse archiveFeatureFlag(Long id, String reason, String actorEmail, Long actorId);

    FeatureFlagStatsResponse getFeatureFlagStats();

    List<FeatureFlagHistoryResponse> getFeatureFlagHistory(Long id);

    void seedDefaultFlagsIfEmpty();
}
