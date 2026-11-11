package com.hyrrapp.modules.referral.budget.repository;

import com.hyrrapp.modules.referral.budget.entity.CampaignBudgetAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CampaignBudgetAuditLogRepository extends JpaRepository<CampaignBudgetAuditLogEntity, Long> {

    Page<CampaignBudgetAuditLogEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);
}

