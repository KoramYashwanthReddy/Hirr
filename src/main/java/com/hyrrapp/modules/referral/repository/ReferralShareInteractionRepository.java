package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralShareInteractionEntity;
import com.hyrrapp.modules.referral.model.ShareInteractionOutcome;
import com.hyrrapp.modules.referral.model.SharingChannel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralShareInteractionRepository extends JpaRepository<ReferralShareInteractionEntity, Long> {

    Optional<ReferralShareInteractionEntity> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);

    List<ReferralShareInteractionEntity> findByTokenIdAndCompanyIdOrderByCreatedAtDesc(Long tokenId, Long companyId);

    List<ReferralShareInteractionEntity> findByCampaignIdAndCompanyIdOrderByCreatedAtDesc(Long campaignId, Long companyId);

    long countByTokenIdAndCompanyId(Long tokenId, Long companyId);

    long countByTokenIdAndCompanyIdAndChannel(Long tokenId, Long companyId, SharingChannel channel);

    long countByTokenIdAndCompanyIdAndOutcome(Long tokenId, Long companyId, ShareInteractionOutcome outcome);

    long countByCompanyIdAndCampaignId(Long companyId, Long campaignId);
}

