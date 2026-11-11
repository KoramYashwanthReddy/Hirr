package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralInteractionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralInteractionRepository extends JpaRepository<ReferralInteractionEntity, Long> {

    Optional<ReferralInteractionEntity> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);

    List<ReferralInteractionEntity> findByAttributionIdOrderByCreatedAtDesc(Long attributionId);

    List<ReferralInteractionEntity> findByCompanyIdAndCandidateUserIdOrderByCreatedAtDesc(Long companyId, Long candidateUserId);

    @Query("SELECT i FROM ReferralInteractionEntity i WHERE i.companyId = :companyId " +
            "AND (:attributionId IS NULL OR i.attributionId = :attributionId) " +
            "AND (:candidateUserId IS NULL OR i.candidateUserId = :candidateUserId) " +
            "AND (:tokenId IS NULL OR i.tokenId = :tokenId) " +
            "ORDER BY i.createdAt DESC")
    Page<ReferralInteractionEntity> searchInteractions(
            @Param("companyId") Long companyId,
            @Param("attributionId") Long attributionId,
            @Param("candidateUserId") Long candidateUserId,
            @Param("tokenId") Long tokenId,
            Pageable pageable
    );
}

