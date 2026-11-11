package com.hyrrapp.modules.referral.budget.repository;

import com.hyrrapp.modules.referral.budget.entity.CampaignBudgetAllocationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CampaignBudgetAllocationRepository extends JpaRepository<CampaignBudgetAllocationEntity, Long> {

    Optional<CampaignBudgetAllocationEntity> findByAllocationReference(String allocationReference);

    Optional<CampaignBudgetAllocationEntity> findByIdempotencyKey(String idempotencyKey);

    Page<CampaignBudgetAllocationEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId, Pageable pageable);

    java.util.List<CampaignBudgetAllocationEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    java.util.List<CampaignBudgetAllocationEntity> findByCompanyId(Long companyId);
}

