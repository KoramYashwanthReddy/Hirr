package com.hyrrapp.modules.referral.completeness.repository;

import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeCompletenessPolicyEntity;
import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyScope;
import com.hyrrapp.modules.referral.completeness.model.CompletenessPolicyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralResumeCompletenessPolicyRepository extends JpaRepository<ReferralResumeCompletenessPolicyEntity, Long> {

    Optional<ReferralResumeCompletenessPolicyEntity> findByPolicyCode(String policyCode);

    List<ReferralResumeCompletenessPolicyEntity> findByCompanyId(Long companyId);

    List<ReferralResumeCompletenessPolicyEntity> findByCompanyIdAndStatus(Long companyId, CompletenessPolicyStatus status);

    Optional<ReferralResumeCompletenessPolicyEntity> findFirstByJobIdAndStatus(Long jobId, CompletenessPolicyStatus status);

    Optional<ReferralResumeCompletenessPolicyEntity> findFirstByCampaignIdAndStatus(Long campaignId, CompletenessPolicyStatus status);

    Optional<ReferralResumeCompletenessPolicyEntity> findFirstByCompanyIdAndScopeAndStatus(Long companyId, CompletenessPolicyScope scope, CompletenessPolicyStatus status);

    Optional<ReferralResumeCompletenessPolicyEntity> findFirstByScopeAndStatus(CompletenessPolicyScope scope, CompletenessPolicyStatus status);

    boolean existsByPolicyCode(String policyCode);
}

