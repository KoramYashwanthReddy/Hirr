package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralCampaignLifecycleHistoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralCampaignLifecycleHistoryRepository extends JpaRepository<ReferralCampaignLifecycleHistoryEntity, Long> {

    Page<ReferralCampaignLifecycleHistoryEntity> findByCampaignIdAndCompanyIdOrderByTransitionTimestampDesc(
            Long campaignId, Long companyId, Pageable pageable);

    List<ReferralCampaignLifecycleHistoryEntity> findByCampaignIdAndCompanyIdOrderByTransitionTimestampDesc(
            Long campaignId, Long companyId);

    Page<ReferralCampaignLifecycleHistoryEntity> findByCompanyIdOrderByTransitionTimestampDesc(
            Long companyId, Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCampaignIdAndCompanyId(Long campaignId, Long companyId);
}

