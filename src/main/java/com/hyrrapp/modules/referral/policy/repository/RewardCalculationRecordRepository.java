package com.hyrrapp.modules.referral.policy.repository;

import com.hyrrapp.modules.referral.policy.entity.RewardCalculationRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RewardCalculationRecordRepository extends JpaRepository<RewardCalculationRecordEntity, Long> {

    Optional<RewardCalculationRecordEntity> findByCalculationReference(String calculationReference);

    Optional<RewardCalculationRecordEntity> findByCompanyIdAndRewardObligationReference(Long companyId, String rewardObligationReference);

    Optional<RewardCalculationRecordEntity> findByIdempotencyKey(String idempotencyKey);

    List<RewardCalculationRecordEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    Page<RewardCalculationRecordEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    List<RewardCalculationRecordEntity> findByCompanyIdAndReferralId(Long companyId, Long referralId);

    List<RewardCalculationRecordEntity> findByCompanyIdAndApplicationId(Long companyId, Long applicationId);

    boolean existsByCompanyIdAndRewardObligationReference(Long companyId, String rewardObligationReference);
}

