package com.hyrrapp.modules.referral.budget.repository;

import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CampaignReferralBudgetRepository extends JpaRepository<CampaignReferralBudgetEntity, Long> {

    Optional<CampaignReferralBudgetEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    Optional<CampaignReferralBudgetEntity> findByBudgetCode(String budgetCode);

    List<CampaignReferralBudgetEntity> findByCompanyId(Long companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM CampaignReferralBudgetEntity b WHERE b.companyId = :companyId AND b.campaignId = :campaignId")
    Optional<CampaignReferralBudgetEntity> findWithLockByCompanyIdAndCampaignId(@Param("companyId") Long companyId, @Param("campaignId") Long campaignId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM CampaignReferralBudgetEntity b WHERE b.id = :id")
    Optional<CampaignReferralBudgetEntity> findWithLockById(@Param("id") Long id);

    @Query("SELECT COALESCE(SUM(b.allocatedBudget), 0) FROM CampaignReferralBudgetEntity b")
    java.math.BigDecimal sumTotalAllocatedBudget();

    @Query("SELECT COALESCE(SUM(b.reservedAmount), 0) FROM CampaignReferralBudgetEntity b")
    java.math.BigDecimal sumTotalReservedBudget();

    @Query("SELECT COALESCE(SUM(b.consumedAmount), 0) FROM CampaignReferralBudgetEntity b")
    java.math.BigDecimal sumTotalConsumedBudget();

    @Query("SELECT COALESCE(SUM(b.availableBudget), 0) FROM CampaignReferralBudgetEntity b")
    java.math.BigDecimal sumTotalAvailableBudget();

    @Query("SELECT COALESCE(SUM(b.allocatedBudget), 0) FROM CampaignReferralBudgetEntity b WHERE b.companyId = :companyId")
    java.math.BigDecimal sumAllocatedBudgetByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT COALESCE(SUM(b.availableBudget), 0) FROM CampaignReferralBudgetEntity b WHERE b.companyId = :companyId")
    java.math.BigDecimal sumAvailableBudgetByCompanyId(@Param("companyId") Long companyId);

    org.springframework.data.domain.Page<CampaignReferralBudgetEntity> findByCompanyId(Long companyId, org.springframework.data.domain.Pageable pageable);
}

