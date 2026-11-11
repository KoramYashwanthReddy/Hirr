package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralSubmissionRepository extends JpaRepository<ReferralSubmissionEntity, Long>, JpaSpecificationExecutor<ReferralSubmissionEntity> {

    Optional<ReferralSubmissionEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<ReferralSubmissionEntity> findByIdAndReferrerUserId(Long id, Long referrerUserId);

    boolean existsByIdAndCompanyId(Long id, Long companyId);

    List<ReferralSubmissionEntity> findByCompanyId(Long companyId);

    Page<ReferralSubmissionEntity> findByCompanyId(Long companyId, Pageable pageable);

    List<ReferralSubmissionEntity> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);

    List<ReferralSubmissionEntity> findByCampaignId(Long campaignId);

    List<ReferralSubmissionEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    List<ReferralSubmissionEntity> findByReferrerUserId(Long referrerUserId);

    List<ReferralSubmissionEntity> findByCandidateUserId(Long candidateUserId);

    List<ReferralSubmissionEntity> findByCandidateEmail(String candidateEmail);

    List<ReferralSubmissionEntity> findByCandidateUserIdAndCompanyId(Long candidateUserId, Long companyId);

    List<ReferralSubmissionEntity> findBySubmittedAtBeforeAndSubmissionStatusIn(
            java.time.LocalDateTime cutoff,
            Collection<ReferralStatus> statuses,
            Pageable pageable);

    List<ReferralSubmissionEntity> findBySubmittedAtBefore(
            java.time.LocalDateTime cutoff,
            Pageable pageable);

    List<ReferralSubmissionEntity> findByCompanyIdAndReferrerUserId(Long companyId, Long referrerUserId);

    List<ReferralSubmissionEntity> findByCompanyIdAndSubmissionStatus(Long companyId, ReferralStatus status);

    List<ReferralSubmissionEntity> findByCompanyIdAndEligibilityStatus(Long companyId, ReferralEligibilityStatus eligibilityStatus);

    List<ReferralSubmissionEntity> findByCompanyIdAndCandidateEmail(Long companyId, String candidateEmail);

    Optional<ReferralSubmissionEntity> findByCompanyIdAndCandidateEmailAndJobId(Long companyId, String candidateEmail, Long jobId);

    Optional<ReferralSubmissionEntity> findByCompanyIdAndCandidateUserIdAndJobId(Long companyId, Long candidateUserId, Long jobId);

    boolean existsByCompanyIdAndCandidateEmailAndJobId(Long companyId, String candidateEmail, Long jobId);

    Optional<ReferralSubmissionEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ReferralSubmissionEntity> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    long countByCompanyIdAndSubmissionStatus(Long companyId, ReferralStatus status);

    long countByCompanyIdAndEligibilityStatus(Long companyId, ReferralEligibilityStatus eligibilityStatus);

    long countBySubmittedAtBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);

    long countBySubmissionStatus(ReferralStatus status);

    long countByLifecycleStatus(com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState lifecycleStatus);

    long countBySubmissionStatusAndSubmittedAtBetween(ReferralStatus status, java.time.LocalDateTime start, java.time.LocalDateTime end);

    long countByLifecycleStatusAndSubmittedAtBetween(com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState lifecycleStatus, java.time.LocalDateTime start, java.time.LocalDateTime end);

    long countByCampaignId(Long campaignId);

    @org.springframework.data.jpa.repository.Query("SELECT s.submissionStatus, COUNT(s) FROM ReferralSubmissionEntity s GROUP BY s.submissionStatus")
    List<Object[]> countGroupedBySubmissionStatus();

    @org.springframework.data.jpa.repository.Query("SELECT s.lifecycleStatus, COUNT(s) FROM ReferralSubmissionEntity s GROUP BY s.lifecycleStatus")
    List<Object[]> countGroupedByLifecycleStatus();

    @org.springframework.data.jpa.repository.Query("SELECT s.campaignId, COUNT(s) FROM ReferralSubmissionEntity s GROUP BY s.campaignId ORDER BY COUNT(s) DESC")
    List<Object[]> countGroupedByCampaignId();
}
