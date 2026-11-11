package com.hyrrapp.modules.referral.policy.repository;

import com.hyrrapp.modules.referral.policy.entity.BountyPolicyVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BountyPolicyVersionRepository extends JpaRepository<BountyPolicyVersionEntity, Long> {

    List<BountyPolicyVersionEntity> findByPolicyIdOrderByVersionNumberDesc(Long policyId);

    Optional<BountyPolicyVersionEntity> findByPolicyIdAndVersionNumber(Long policyId, Integer versionNumber);

    Optional<BountyPolicyVersionEntity> findFirstByPolicyIdOrderByVersionNumberDesc(Long policyId);
}

