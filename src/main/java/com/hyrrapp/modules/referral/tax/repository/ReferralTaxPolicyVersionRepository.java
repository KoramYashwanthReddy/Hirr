package com.hyrrapp.modules.referral.tax.repository;

import com.hyrrapp.modules.referral.tax.entity.ReferralTaxPolicyVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralTaxPolicyVersionRepository extends JpaRepository<ReferralTaxPolicyVersionEntity, Long> {

    List<ReferralTaxPolicyVersionEntity> findByPolicyIdOrderByVersionNumberDesc(Long policyId);

    Optional<ReferralTaxPolicyVersionEntity> findByPolicyIdAndVersionNumber(Long policyId, Integer versionNumber);
}
