package com.hyrrapp.modules.referral.consent.repository;

import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateConsentEntity;
import com.hyrrapp.modules.referral.consent.model.ConsentPurpose;
import com.hyrrapp.modules.referral.consent.model.ConsentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCandidateConsentRepository extends JpaRepository<ReferralCandidateConsentEntity, Long> {

    Optional<ReferralCandidateConsentEntity> findByCandidateUserIdAndConsentPurposeAndCompanyId(
            Long candidateUserId, ConsentPurpose consentPurpose, Long companyId);

    List<ReferralCandidateConsentEntity> findByJobApplicationIdAndConsentPurpose(
            Long jobApplicationId, ConsentPurpose consentPurpose);

    List<ReferralCandidateConsentEntity> findByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);

    List<ReferralCandidateConsentEntity> findByJobApplicationIdOrderByCreatedAtDesc(Long jobApplicationId);

    List<ReferralCandidateConsentEntity> findByReferralSubmissionIdOrderByCreatedAtDesc(Long referralSubmissionId);

    Optional<ReferralCandidateConsentEntity> findByIdempotencyKey(String idempotencyKey);

    boolean existsByJobApplicationIdAndConsentPurposeAndConsentStatus(
            Long jobApplicationId, ConsentPurpose consentPurpose, ConsentStatus consentStatus);
}

