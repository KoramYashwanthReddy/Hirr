package com.hyrrapp.modules.referral.budget.repository;

import com.hyrrapp.modules.referral.budget.entity.ReferralBudgetConsumptionRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralBudgetConsumptionRecordRepository extends JpaRepository<ReferralBudgetConsumptionRecordEntity, Long> {

    Optional<ReferralBudgetConsumptionRecordEntity> findByConsumptionReference(String consumptionReference);

    Optional<ReferralBudgetConsumptionRecordEntity> findByIdempotencyKey(String idempotencyKey);

    Page<ReferralBudgetConsumptionRecordEntity> findByCompanyId(Long companyId, Pageable pageable);

    java.util.List<ReferralBudgetConsumptionRecordEntity> findByCompanyId(Long companyId);

    java.util.List<ReferralBudgetConsumptionRecordEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    Page<ReferralBudgetConsumptionRecordEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    Page<ReferralBudgetConsumptionRecordEntity> findByReservationId(Long reservationId, Pageable pageable);

    Optional<ReferralBudgetConsumptionRecordEntity> findByReservationIdAndRewardObligationReference(Long reservationId, String rewardObligationReference);
}

