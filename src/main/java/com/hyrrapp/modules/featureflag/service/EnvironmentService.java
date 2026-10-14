package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.EnvironmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface EnvironmentService {

    EnvironmentResponse createEnvironment(CreateEnvironmentRequest request, Long actorId, String actorEmail);

    Page<EnvironmentResponse> getEnvironments(EnvironmentStatus status, String search, Pageable pageable);

    List<EnvironmentResponse> getAllActiveEnvironments();

    EnvironmentResponse getEnvironmentById(Long id);

    EnvironmentResponse getEnvironmentByKey(String key);

    EnvironmentResponse updateEnvironment(Long id, UpdateEnvironmentRequest request, Long actorId, String actorEmail);

    EnvironmentResponse updateEnvironmentStatus(Long id, EnvironmentStatus newStatus, Long actorId, String actorEmail);

    EnvironmentResponse archiveEnvironment(Long id, Long actorId, String actorEmail);

    EnvironmentStatsResponse getStats();

    Page<FeatureEnvironmentConfigResponse> getFeatureConfigsForEnvironment(Long environmentId, String search, Pageable pageable);

    FeatureEnvironmentConfigResponse getFeatureConfigForEnvironment(Long environmentId, Long featureId);

    FeatureEnvironmentConfigResponse updateFeatureEnvironmentConfig(
            Long environmentId,
            Long featureId,
            UpdateFeatureEnvironmentConfigRequest request,
            Long actorId,
            String actorEmail
    );

    /**
     * Resolves the effective enabled state of a feature flag in the runtime environment.
     * Guaranteed safe default: false.
     */
    boolean isFeatureEnabledInRuntime(String flagKey);

    /**
     * Resolves the effective enabled state of a feature flag in a specified environment key.
     * Guaranteed safe default: false.
     */
    boolean isFeatureEnabled(String flagKey, String environmentKey);

    void seedDefaultEnvironmentsIfEmpty();
}
