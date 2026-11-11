package com.hyrrapp.modules.referral.consent.repository;

import com.hyrrapp.modules.referral.consent.entity.ReferralVerificationEvidenceEntity;
import com.hyrrapp.modules.referral.consent.model.EvidenceVerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralVerificationEvidenceRepository extends JpaRepository<ReferralVerificationEvidenceEntity, Long> {

    List<ReferralVerificationEvidenceEntity> findByJobApplicationIdOrderByCreatedAtDesc(Long jobApplicationId);

    List<ReferralVerificationEvidenceEntity> findByReferralSubmissionIdOrderByCreatedAtDesc(Long referralSubmissionId);

    List<ReferralVerificationEvidenceEntity> findByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);

    List<ReferralVerificationEvidenceEntity> findByVerificationRecordIdAndVerificationRecordTypeOrderByCreatedAtDesc(
            Long verificationRecordId, String verificationRecordType);

    Page<ReferralVerificationEvidenceEntity> findByCompanyIdAndVerificationStatusOrderByCreatedAtAsc(
            Long companyId, EvidenceVerificationStatus status, Pageable pageable);

    Page<ReferralVerificationEvidenceEntity> findByVerificationStatusOrderByCreatedAtAsc(
            EvidenceVerificationStatus status, Pageable pageable);

    Optional<ReferralVerificationEvidenceEntity> findByIdempotencyKey(String idempotencyKey);

    List<ReferralVerificationEvidenceEntity> findByRetentionExpiresAtBeforeAndIsArchivedFalse(
            java.time.LocalDateTime cutoff,
            Pageable pageable);
}

