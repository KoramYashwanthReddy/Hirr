package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralAttributionEntity;
import com.hyrrapp.modules.referral.model.AttributionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralAttributionRepository extends JpaRepository<ReferralAttributionEntity, Long> {

    // First-touch lookup by candidate user ID in JOB_SPECIFIC scope
    Optional<ReferralAttributionEntity> findFirstByCompanyIdAndJobIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
            Long companyId,
            Long jobId,
            Long candidateUserId,
            Collection<AttributionStatus> statuses
    );

    // First-touch lookup by candidate user ID in CAMPAIGN scope
    Optional<ReferralAttributionEntity> findFirstByCompanyIdAndCampaignIdAndCandidateUserIdAndStatusInOrderByFirstInteractionAtAsc(
            Long companyId,
            Long campaignId,
            Long candidateUserId,
            Collection<AttributionStatus> statuses
    );

    // Any active attribution for candidate within company
    List<ReferralAttributionEntity> findByCompanyIdAndCandidateUserIdAndStatusIn(
            Long companyId,
            Long candidateUserId,
            Collection<AttributionStatus> statuses
    );

    // First-touch lookup by candidate email in JOB_SPECIFIC scope
    Optional<ReferralAttributionEntity> findFirstByCompanyIdAndJobIdAndCandidateEmailIgnoreCaseAndStatusInOrderByFirstInteractionAtAsc(
            Long companyId,
            Long jobId,
            String candidateEmail,
            Collection<AttributionStatus> statuses
    );

    // First-touch lookup by candidate email in CAMPAIGN scope
    Optional<ReferralAttributionEntity> findFirstByCompanyIdAndCampaignIdAndCandidateEmailIgnoreCaseAndStatusInOrderByFirstInteractionAtAsc(
            Long companyId,
            Long campaignId,
            String candidateEmail,
            Collection<AttributionStatus> statuses
    );

    // Lookup by job application ID
    Optional<ReferralAttributionEntity> findByJobApplicationId(Long jobApplicationId);

    // Idempotency lookup
    Optional<ReferralAttributionEntity> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);

    // Tenant-isolated lookups
    List<ReferralAttributionEntity> findByCompanyId(Long companyId);

    List<ReferralAttributionEntity> findByCompanyIdAndCandidateEmail(Long companyId, String candidateEmail);

    List<ReferralAttributionEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    List<ReferralAttributionEntity> findByCompanyIdAndJobId(Long companyId, Long jobId);

    List<ReferralAttributionEntity> findByCandidateUserId(Long candidateUserId);

    List<ReferralAttributionEntity> findByReferrerUserId(Long referrerUserId);

    List<ReferralAttributionEntity> findByTokenId(Long tokenId);

    @Query("SELECT a FROM ReferralAttributionEntity a WHERE a.companyId = :companyId " +
           "AND (:campaignId IS NULL OR a.campaignId = :campaignId) " +
           "AND (:jobId IS NULL OR a.jobId = :jobId) " +
           "AND (:candidateUserId IS NULL OR a.candidateUserId = :candidateUserId) " +
           "AND (:status IS NULL OR a.status = :status) " +
           "ORDER BY a.firstInteractionAt DESC")
    List<ReferralAttributionEntity> searchAttributions(
            @Param("companyId") Long companyId,
            @Param("campaignId") Long campaignId,
            @Param("jobId") Long jobId,
            @Param("candidateUserId") Long candidateUserId,
            @Param("status") AttributionStatus status
    );
}

