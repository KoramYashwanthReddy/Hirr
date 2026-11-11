package com.hyrrapp.modules.referral.recovery.repository;

import com.hyrrapp.modules.referral.recovery.entity.CampaignBudgetRecoveryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CampaignBudgetRecoveryRepository extends JpaRepository<CampaignBudgetRecoveryEntity, Long> {

    Optional<CampaignBudgetRecoveryEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<CampaignBudgetRecoveryEntity> findByRecoveryReference(String recoveryReference);

    Page<CampaignBudgetRecoveryEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    List<CampaignBudgetRecoveryEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    List<CampaignBudgetRecoveryEntity> findByCompanyId(Long companyId);
}

