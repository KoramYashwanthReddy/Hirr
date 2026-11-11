package com.hyrrapp.modules.referral.consent.repository;

import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateDisclosureEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCandidateDisclosureRepository extends JpaRepository<ReferralCandidateDisclosureEntity, Long> {

    Optional<ReferralCandidateDisclosureEntity> findByCandidateUserIdAndJobApplicationId(Long candidateUserId, Long jobApplicationId);

    Optional<ReferralCandidateDisclosureEntity> findFirstByJobApplicationIdOrderByCreatedAtDesc(Long jobApplicationId);

    List<ReferralCandidateDisclosureEntity> findByReferralSubmissionIdOrderByCreatedAtDesc(Long referralSubmissionId);

    List<ReferralCandidateDisclosureEntity> findByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);

    Optional<ReferralCandidateDisclosureEntity> findByIdempotencyKey(String idempotencyKey);
}

