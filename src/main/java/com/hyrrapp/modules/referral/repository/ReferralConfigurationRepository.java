package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralConfigurationEntity;
import com.hyrrapp.modules.referral.model.ReferralConfigCategory;
import com.hyrrapp.modules.referral.model.ReferralConfigScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Module 08: Referral Configuration Management & Feature Flag Framework.
 */
@Repository
public interface ReferralConfigurationRepository extends JpaRepository<ReferralConfigurationEntity, Long> {

    Optional<ReferralConfigurationEntity> findByConfigKeyAndConfigScopeAndCompanyIdIsNull(
            String configKey,
            ReferralConfigScope configScope
    );

    Optional<ReferralConfigurationEntity> findByConfigKeyAndConfigScopeAndCompanyId(
            String configKey,
            ReferralConfigScope configScope,
            Long companyId
    );

    List<ReferralConfigurationEntity> findByConfigScopeAndCompanyIdIsNullOrderByConfigKeyAsc(
            ReferralConfigScope configScope
    );

    List<ReferralConfigurationEntity> findByConfigScopeAndCompanyIdOrderByConfigKeyAsc(
            ReferralConfigScope configScope,
            Long companyId
    );

    List<ReferralConfigurationEntity> findByConfigScopeAndCompanyIdAndCategoryOrderByConfigKeyAsc(
            ReferralConfigScope configScope,
            Long companyId,
            ReferralConfigCategory category
    );
}

