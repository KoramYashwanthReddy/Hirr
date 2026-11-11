package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralPolicyVersionEntity;
import com.hyrrapp.modules.referral.model.PolicyVersionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralPolicyVersionRepository extends JpaRepository<ReferralPolicyVersionEntity, Long> {

    Optional<ReferralPolicyVersionEntity> findByIdAndCompanyId(Long id, Long companyId);

    List<ReferralPolicyVersionEntity> findByCompanyIdOrderByPolicyCodeAscVersionNumberDesc(Long companyId);

    List<ReferralPolicyVersionEntity> findByCompanyIdAndStatusOrderByPolicyCodeAscVersionNumberDesc(
            Long companyId, PolicyVersionStatus status);

    Optional<ReferralPolicyVersionEntity> findFirstByCompanyIdAndPolicyCodeOrderByVersionNumberDesc(
            Long companyId, String policyCode);

    Optional<ReferralPolicyVersionEntity> findFirstByCompanyIdAndStatusOrderByVersionNumberDesc(
            Long companyId, PolicyVersionStatus status);

    Optional<ReferralPolicyVersionEntity> findByCompanyIdAndPolicyCodeAndVersionNumber(
            Long companyId, String policyCode, Integer versionNumber);

    boolean existsByCompanyIdAndPolicyCode(Long companyId, String policyCode);
}

