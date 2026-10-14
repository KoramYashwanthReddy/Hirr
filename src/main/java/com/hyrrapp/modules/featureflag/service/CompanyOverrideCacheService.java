package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagCompanyOverride;

import java.util.Optional;

public interface CompanyOverrideCacheService {

    Optional<FeatureFlagCompanyOverride> get(Long companyId, Long featureFlagId, Long environmentId);

    void put(Long companyId, Long featureFlagId, Long environmentId, Optional<FeatureFlagCompanyOverride> override);

    void evict(Long companyId, Long featureFlagId, Long environmentId);

    void evictCompany(Long companyId);

    void clear();
}
