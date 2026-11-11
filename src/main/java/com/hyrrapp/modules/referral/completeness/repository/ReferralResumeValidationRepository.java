package com.hyrrapp.modules.referral.completeness.repository;

import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeValidationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralResumeValidationRepository extends JpaRepository<ReferralResumeValidationEntity, Long> {

    Optional<ReferralResumeValidationEntity> findByValidationReference(String validationReference);

    Optional<ReferralResumeValidationEntity> findFirstByReferralSubmissionIdAndIsCurrentTrue(Long referralSubmissionId);

    Optional<ReferralResumeValidationEntity> findFirstByCandidateUserIdAndDocumentIdAndIsCurrentTrue(Long candidateUserId, Long documentId);

    List<ReferralResumeValidationEntity> findByReferralSubmissionIdOrderByEvaluatedAtDesc(Long referralSubmissionId);

    List<ReferralResumeValidationEntity> findByCandidateUserIdOrderByEvaluatedAtDesc(Long candidateUserId);

    List<ReferralResumeValidationEntity> findByCompanyIdOrderByEvaluatedAtDesc(Long companyId);
}

