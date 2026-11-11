package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralIdentityEvaluationEntity;
import com.hyrrapp.modules.referral.model.IdentityRelationshipType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralIdentityEvaluationRepository extends JpaRepository<ReferralIdentityEvaluationEntity, Long> {

    Optional<ReferralIdentityEvaluationEntity> findByEvaluationReference(String evaluationReference);

    Optional<ReferralIdentityEvaluationEntity> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);

    Optional<ReferralIdentityEvaluationEntity> findFirstByCompanyIdAndReferralIdOrderByEvaluatedAtDesc(Long companyId, Long referralId);

    Optional<ReferralIdentityEvaluationEntity> findFirstByReferralIdOrderByEvaluatedAtDesc(Long referralId);

    Page<ReferralIdentityEvaluationEntity> findByCompanyIdAndReferralIdOrderByEvaluatedAtDesc(Long companyId, Long referralId, Pageable pageable);

    Page<ReferralIdentityEvaluationEntity> findByCompanyIdAndPrimaryRelationshipOrderByEvaluatedAtDesc(
            Long companyId, IdentityRelationshipType primaryRelationship, Pageable pageable);

    Page<ReferralIdentityEvaluationEntity> findByCompanyIdOrderByEvaluatedAtDesc(Long companyId, Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndIsSelfReferralTrue(Long companyId);

    long countByCompanyIdAndRequiresHumanReviewTrue(Long companyId);

    long countByCompanyIdAndPrimaryRelationship(Long companyId, IdentityRelationshipType primaryRelationship);

    List<ReferralIdentityEvaluationEntity> findByCompanyIdAndReferrerUserId(Long companyId, Long referrerUserId);

    List<ReferralIdentityEvaluationEntity> findByCompanyIdAndCandidateUserId(Long companyId, Long candidateUserId);
}

