package com.hyrrapp.modules.billing.policy.repository;

import com.hyrrapp.modules.billing.policy.entity.CompanyPolicyOverrideEntity;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyPolicyOverrideRepository extends JpaRepository<CompanyPolicyOverrideEntity, Long> {

    List<CompanyPolicyOverrideEntity> findByCompanyId(Long companyId);

    Optional<CompanyPolicyOverrideEntity> findByCompanyIdAndFeatureKeyAndPolicyCategory(
            Long companyId, String featureKey, PolicyCategory policyCategory
    );

    Optional<CompanyPolicyOverrideEntity> findByCompanyIdAndFeatureKey(Long companyId, String featureKey);

    void deleteByCompanyIdAndFeatureKeyAndPolicyCategory(
            Long companyId, String featureKey, PolicyCategory policyCategory
    );
}

