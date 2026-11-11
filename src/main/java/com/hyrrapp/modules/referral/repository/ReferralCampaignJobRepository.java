package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralCampaignJobEntity;
import com.hyrrapp.modules.referral.model.ReferralCampaignJobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCampaignJobRepository extends JpaRepository<ReferralCampaignJobEntity, Long> {

    List<ReferralCampaignJobEntity> findByCampaignIdAndCompanyIdOrderByDisplayPriorityDescCreatedAtDesc(
            Long campaignId, Long companyId);

    List<ReferralCampaignJobEntity> findByCampaignIdAndCompanyIdAndStatusOrderByDisplayPriorityDescCreatedAtDesc(
            Long campaignId, Long companyId, ReferralCampaignJobStatus status);

    Optional<ReferralCampaignJobEntity> findByCampaignIdAndJobId(Long campaignId, Long jobId);

    Optional<ReferralCampaignJobEntity> findByCompanyIdAndCampaignIdAndJobId(Long companyId, Long campaignId, Long jobId);

    boolean existsByCampaignIdAndJobId(Long campaignId, Long jobId);

    boolean existsByCampaignIdAndJobIdAndStatus(Long campaignId, Long jobId, ReferralCampaignJobStatus status);

    long countByCampaignIdAndCompanyId(Long campaignId, Long companyId);

    long countByCampaignIdAndCompanyIdAndStatus(Long campaignId, Long companyId, ReferralCampaignJobStatus status);

    long countByCampaignIdAndStatus(Long campaignId, ReferralCampaignJobStatus status);

    @Query("SELECT j.jobId FROM ReferralCampaignJobEntity j " +
           "WHERE j.campaignId = :campaignId AND j.companyId = :companyId AND j.status = 'ACTIVE'")
    List<Long> findActiveJobIdsByCampaignAndCompany(
            @Param("campaignId") Long campaignId,
            @Param("companyId") Long companyId);
}

