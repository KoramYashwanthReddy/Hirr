package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralAttributionConflictEntity;
import com.hyrrapp.modules.referral.model.ConflictClassification;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralAttributionConflictRepository extends JpaRepository<ReferralAttributionConflictEntity, Long> {

    Optional<ReferralAttributionConflictEntity> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);

    Optional<ReferralAttributionConflictEntity> findFirstByAttributionIdAndCompetingReferrerUserIdAndStatusIn(
            Long attributionId,
            Long competingReferrerUserId,
            Collection<ConflictStatus> statuses
    );

    List<ReferralAttributionConflictEntity> findByAttributionIdOrderByCreatedAtDesc(Long attributionId);

    List<ReferralAttributionConflictEntity> findByCompanyIdAndCandidateEmail(Long companyId, String candidateEmail);

    List<ReferralAttributionConflictEntity> findByCompanyIdAndCandidateUserId(Long companyId, Long candidateUserId);

    List<ReferralAttributionConflictEntity> findByCompanyIdAndStatusOrderByCreatedAtDesc(Long companyId, ConflictStatus status);

    @Query("SELECT c FROM ReferralAttributionConflictEntity c WHERE c.companyId = :companyId " +
            "AND (:campaignId IS NULL OR c.campaignId = :campaignId) " +
            "AND (:jobId IS NULL OR c.jobId = :jobId) " +
            "AND (:status IS NULL OR c.status = :status) " +
            "AND (:classification IS NULL OR c.conflictClassification = :classification) " +
            "ORDER BY c.createdAt DESC")
    Page<ReferralAttributionConflictEntity> searchConflicts(
            @Param("companyId") Long companyId,
            @Param("campaignId") Long campaignId,
            @Param("jobId") Long jobId,
            @Param("status") ConflictStatus status,
            @Param("classification") ConflictClassification classification,
            Pageable pageable
    );

    long countByCompanyIdAndStatus(Long companyId, ConflictStatus status);

    long countByStatus(ConflictStatus status);

    List<ReferralAttributionConflictEntity> findByStatus(ConflictStatus status);

    List<ReferralAttributionConflictEntity> findByCandidateEmail(String candidateEmail);
}

