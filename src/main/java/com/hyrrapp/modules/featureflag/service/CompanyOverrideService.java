package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.CompanyOverrideStatus;
import com.hyrrapp.modules.featureflag.entity.CompanyOverrideType;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagCompanyOverride;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface CompanyOverrideService {

    CompanyOverrideResponse createOverride(CreateCompanyOverrideRequest request, Long actorId, String actorEmail);

    CompanyOverrideResponse updateOverride(Long overrideId, UpdateCompanyOverrideRequest request, Long actorId, String actorEmail);

    CompanyOverrideResponse revokeOverride(Long overrideId, Long actorId, String actorEmail);

    CompanyOverrideResponse getOverrideById(Long overrideId);

    PageResponse<CompanyOverrideResponse> getOverrides(
            Long companyId,
            Long featureFlagId,
            Long environmentId,
            CompanyOverrideType overrideType,
            CompanyOverrideStatus status,
            String search,
            Pageable pageable
    );

    List<CompanyOverrideResponse> getOverridesForCompany(Long companyId);

    CompanyOverrideStatsResponse getOverrideStats();

    List<CompanyOverrideHistoryResponse> getOverrideHistory(Long overrideId);

    Optional<FeatureFlagCompanyOverride> getApplicableActiveOverride(Long companyId, Long featureFlagId, Long environmentId);

    CompanyEffectiveFeatureResponse getEffectiveEvaluationForCompany(Long companyId, String featureKey);

    int processStatusTransitions();
}
