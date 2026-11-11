package com.hyrrapp.modules.referral.distribution.repository;

import com.hyrrapp.modules.referral.distribution.entity.CommissionPolicyVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CommissionPolicyVersionRepository extends JpaRepository<CommissionPolicyVersionEntity, Long> {

    List<CommissionPolicyVersionEntity> findByPolicyIdOrderByVersionNumberDesc(Long policyId);

    Optional<CommissionPolicyVersionEntity> findByPolicyIdAndVersionNumber(Long policyId, Integer versionNumber);

    Optional<CommissionPolicyVersionEntity> findFirstByPolicyIdOrderByVersionNumberDesc(Long policyId);
}

