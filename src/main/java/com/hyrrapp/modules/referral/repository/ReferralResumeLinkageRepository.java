package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralResumeLinkageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralResumeLinkageRepository extends JpaRepository<ReferralResumeLinkageEntity, Long> {

    Optional<ReferralResumeLinkageEntity> findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(Long referralSubmissionId);

    List<ReferralResumeLinkageEntity> findByReferralSubmissionIdOrderByResumeVersionDesc(Long referralSubmissionId);

    List<ReferralResumeLinkageEntity> findByCandidateUserIdAndIsActiveTrueOrderByResumeVersionDesc(Long candidateUserId);

    List<ReferralResumeLinkageEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Optional<ReferralResumeLinkageEntity> findByReferralSubmissionIdAndDocumentIdAndResumeVersion(Long referralSubmissionId, Long documentId, Integer resumeVersion);

    List<ReferralResumeLinkageEntity> findByCandidateUserIdAndDocumentId(Long candidateUserId, Long documentId);
}

