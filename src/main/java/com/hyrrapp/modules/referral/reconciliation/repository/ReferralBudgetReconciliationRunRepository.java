package com.hyrrapp.modules.referral.reconciliation.repository;

import com.hyrrapp.modules.referral.reconciliation.entity.ReferralBudgetReconciliationRunEntity;
import com.hyrrapp.modules.referral.reconciliation.enums.ReconciliationRunStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralBudgetReconciliationRunRepository extends JpaRepository<ReferralBudgetReconciliationRunEntity, Long> {

    Optional<ReferralBudgetReconciliationRunEntity> findByReconciliationReference(String reconciliationReference);

    Page<ReferralBudgetReconciliationRunEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralBudgetReconciliationRunEntity> findByCompanyIdAndStatus(Long companyId, ReconciliationRunStatus status, Pageable pageable);

    Page<ReferralBudgetReconciliationRunEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    boolean existsByCompanyIdAndStatusIn(Long companyId, java.util.Collection<ReconciliationRunStatus> statuses);

    boolean existsByCompanyIdAndCampaignIdAndStatusIn(Long companyId, Long campaignId, java.util.Collection<ReconciliationRunStatus> statuses);
}

