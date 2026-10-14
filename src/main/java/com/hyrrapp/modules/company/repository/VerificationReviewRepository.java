package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationReviewRepository extends JpaRepository<VerificationReview, Long> {

    List<VerificationReview> findByVerificationCaseIdOrderByCreatedAtDesc(Long verificationCaseId);

    List<VerificationReview> findByVerificationCaseCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<VerificationReview> findByVerificationStageIdOrderByCreatedAtDesc(Long verificationStageId);

    List<VerificationReview> findByVerificationCaseIdAndStageKeyOrderByCreatedAtDesc(Long verificationCaseId, String stageKey);
}
