package com.hyrrapp.modules.referral.completeness.repository;

import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeCompletenessPolicyVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralResumeCompletenessPolicyVersionRepository extends JpaRepository<ReferralResumeCompletenessPolicyVersionEntity, Long> {

    Optional<ReferralResumeCompletenessPolicyVersionEntity> findByPolicyIdAndVersionNumber(Long policyId, Integer versionNumber);

    List<ReferralResumeCompletenessPolicyVersionEntity> findByPolicyIdOrderByVersionNumberDesc(Long policyId);
}

