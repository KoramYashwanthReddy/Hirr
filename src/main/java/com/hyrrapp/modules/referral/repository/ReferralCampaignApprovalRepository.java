package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralCampaignApprovalEntity;
import com.hyrrapp.modules.referral.model.CampaignApprovalDecision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCampaignApprovalRepository extends JpaRepository<ReferralCampaignApprovalEntity, Long> {

    List<ReferralCampaignApprovalEntity> findByCampaignIdAndCompanyIdOrderByCreatedAtDesc(
            Long campaignId, Long companyId);

    Optional<ReferralCampaignApprovalEntity> findFirstByCampaignIdAndCompanyIdOrderByCreatedAtDesc(
            Long campaignId, Long companyId);

    List<ReferralCampaignApprovalEntity> findByCompanyIdAndDecisionOrderByCreatedAtDesc(
            Long companyId, CampaignApprovalDecision decision);
}

