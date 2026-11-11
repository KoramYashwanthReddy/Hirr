package com.hyrrapp.modules.referral.distribution.repository;

import com.hyrrapp.modules.referral.distribution.entity.RewardDistributionRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RewardDistributionRecordRepository extends JpaRepository<RewardDistributionRecordEntity, Long> {

    Optional<RewardDistributionRecordEntity> findByDistributionReference(String distributionReference);

    Optional<RewardDistributionRecordEntity> findByCompanyIdAndRewardObligationReference(Long companyId, String rewardObligationReference);

    Optional<RewardDistributionRecordEntity> findByIdempotencyKey(String idempotencyKey);

    Page<RewardDistributionRecordEntity> findByCompanyId(Long companyId, Pageable pageable);

    java.util.List<RewardDistributionRecordEntity> findByCompanyId(Long companyId);

    java.util.List<RewardDistributionRecordEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    Page<RewardDistributionRecordEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    List<RewardDistributionRecordEntity> findByCompanyIdAndReferralId(Long companyId, Long referralId);

    List<RewardDistributionRecordEntity> findByCompanyIdAndApplicationId(Long companyId, Long applicationId);

    boolean existsByCompanyIdAndRewardObligationReference(Long companyId, String rewardObligationReference);
}

