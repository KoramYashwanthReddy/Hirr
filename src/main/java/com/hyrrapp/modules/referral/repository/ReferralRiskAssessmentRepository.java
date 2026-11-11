package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralRiskAssessmentEntity;
import com.hyrrapp.modules.referral.model.RiskAssessmentStatus;
import com.hyrrapp.modules.referral.model.RiskCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralRiskAssessmentRepository extends JpaRepository<ReferralRiskAssessmentEntity, Long> {

    Optional<ReferralRiskAssessmentEntity> findFirstByCompanyIdAndReferralIdOrderByAssessedAtDesc(Long companyId, Long referralId);

    Page<ReferralRiskAssessmentEntity> findByCompanyIdAndReferralIdOrderByAssessedAtDesc(Long companyId, Long referralId, Pageable pageable);

    Page<ReferralRiskAssessmentEntity> findByCompanyIdAndRiskCategoryOrderByAssessedAtDesc(Long companyId, RiskCategory category, Pageable pageable);

    Page<ReferralRiskAssessmentEntity> findByCompanyIdOrderByAssessedAtDesc(Long companyId, Pageable pageable);

    Optional<ReferralRiskAssessmentEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<ReferralRiskAssessmentEntity> findByAssessmentReferenceAndCompanyId(String assessmentReference, Long companyId);

    Optional<ReferralRiskAssessmentEntity> findByIdempotencyKeyAndCompanyId(String idempotencyKey, Long companyId);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndRiskCategory(Long companyId, RiskCategory riskCategory);

    long countByCompanyIdAndRequiresHumanReviewTrue(Long companyId);

    long countByCompanyIdAndAssessmentStatus(Long companyId, RiskAssessmentStatus status);
}

