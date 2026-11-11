package com.hyrrapp.modules.referral.maturation.repository;

import com.hyrrapp.modules.referral.maturation.entity.ReferralRewardRetentionPolicyEntity;
import com.hyrrapp.modules.referral.maturation.enums.RetentionPolicyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralRewardRetentionPolicyRepository extends JpaRepository<ReferralRewardRetentionPolicyEntity, Long> {

    Optional<ReferralRewardRetentionPolicyEntity> findByPolicyCodeAndCompanyIdAndVersionNumber(
            String policyCode, Long companyId, Integer versionNumber);

    Optional<ReferralRewardRetentionPolicyEntity> findFirstByCompanyIdAndCampaignIdAndStatusOrderByVersionNumberDesc(
            Long companyId, Long campaignId, RetentionPolicyStatus status);

    Optional<ReferralRewardRetentionPolicyEntity> findFirstByCompanyIdAndCampaignIdIsNullAndStatusOrderByVersionNumberDesc(
            Long companyId, RetentionPolicyStatus status);

    Optional<ReferralRewardRetentionPolicyEntity> findFirstByCompanyIdIsNullAndCampaignIdIsNullAndStatusOrderByVersionNumberDesc(
            RetentionPolicyStatus status);

    Page<ReferralRewardRetentionPolicyEntity> findByCompanyId(Long companyId, Pageable pageable);
}

