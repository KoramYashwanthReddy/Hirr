package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralRiskPolicyVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralRiskPolicyVersionRepository extends JpaRepository<ReferralRiskPolicyVersionEntity, Long> {

    Optional<ReferralRiskPolicyVersionEntity> findByPolicyCodeAndStatus(String policyCode, String status);

    Optional<ReferralRiskPolicyVersionEntity> findFirstByStatusOrderByEffectiveFromDesc(String status);
}

