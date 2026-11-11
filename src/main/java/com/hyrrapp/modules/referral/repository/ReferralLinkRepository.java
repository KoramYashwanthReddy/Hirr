package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralLinkRepository extends JpaRepository<ReferralLinkEntity, Long> {

    Optional<ReferralLinkEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<ReferralLinkEntity> findByIdAndReferrerUserId(Long id, Long referrerUserId);

    boolean existsByIdAndCompanyId(Long id, Long companyId);

    Optional<ReferralLinkEntity> findByToken(String token);

    Optional<ReferralLinkEntity> findByTokenAndCompanyId(String token, Long companyId);

    boolean existsByToken(String token);

    List<ReferralLinkEntity> findByCompanyId(Long companyId);

    List<ReferralLinkEntity> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);

    List<ReferralLinkEntity> findByCampaignId(Long campaignId);

    List<ReferralLinkEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    List<ReferralLinkEntity> findByReferrerUserId(Long referrerUserId);

    List<ReferralLinkEntity> findByCompanyIdAndReferrerUserId(Long companyId, Long referrerUserId);

    Optional<ReferralLinkEntity> findByCampaignIdAndReferrerUserIdAndJobId(Long campaignId, Long referrerUserId, Long jobId);

    Optional<ReferralLinkEntity> findByCompanyIdAndCampaignIdAndReferrerUserIdAndJobId(
            Long companyId, Long campaignId, Long referrerUserId, Long jobId);

    long countByCompanyId(Long companyId);

    long countByCampaignId(Long campaignId);

    long countByCompanyIdAndCampaignId(Long companyId, Long campaignId);
}
