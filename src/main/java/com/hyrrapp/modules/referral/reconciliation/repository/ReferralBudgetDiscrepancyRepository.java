package com.hyrrapp.modules.referral.reconciliation.repository;

import com.hyrrapp.modules.referral.reconciliation.entity.ReferralBudgetDiscrepancyEntity;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyCategory;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyInvestigationStatus;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancySeverity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralBudgetDiscrepancyRepository extends JpaRepository<ReferralBudgetDiscrepancyEntity, Long> {

    Optional<ReferralBudgetDiscrepancyEntity> findByDiscrepancyReference(String discrepancyReference);

    Page<ReferralBudgetDiscrepancyEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralBudgetDiscrepancyEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    Page<ReferralBudgetDiscrepancyEntity> findByReconciliationRunId(Long runId, Pageable pageable);

    Page<ReferralBudgetDiscrepancyEntity> findByCompanyIdAndInvestigationStatus(Long companyId, DiscrepancyInvestigationStatus status, Pageable pageable);

    Page<ReferralBudgetDiscrepancyEntity> findByCompanyIdAndCategory(Long companyId, DiscrepancyCategory category, Pageable pageable);

    Page<ReferralBudgetDiscrepancyEntity> findByCompanyIdAndSeverity(Long companyId, DiscrepancySeverity severity, Pageable pageable);

    long countByCompanyIdAndInvestigationStatus(Long companyId, DiscrepancyInvestigationStatus status);

    long countByReconciliationRunId(Long runId);
}

