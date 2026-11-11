package com.hyrrapp.modules.referral.budget.repository;

import com.hyrrapp.modules.referral.budget.entity.ReferralFinancialLimitEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralFinancialLimitRepository extends JpaRepository<ReferralFinancialLimitEntity, Long> {

    Optional<ReferralFinancialLimitEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    Optional<ReferralFinancialLimitEntity> findByCompanyIdAndCampaignIdIsNull(Long companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM ReferralFinancialLimitEntity l WHERE l.companyId = :companyId AND l.campaignId = :campaignId")
    Optional<ReferralFinancialLimitEntity> findWithLockByCompanyIdAndCampaignId(@Param("companyId") Long companyId, @Param("campaignId") Long campaignId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM ReferralFinancialLimitEntity l WHERE l.companyId = :companyId AND l.campaignId IS NULL")
    Optional<ReferralFinancialLimitEntity> findWithLockByCompanyIdAndCampaignIdIsNull(@Param("companyId") Long companyId);
}

