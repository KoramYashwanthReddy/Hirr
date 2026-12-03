package com.hyrrapp.common.policy.governance.repository;

import com.hyrrapp.common.policy.governance.entity.PolicyGovernanceVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PolicyGovernanceVersionRepository extends JpaRepository<PolicyGovernanceVersionEntity, String> {
    List<PolicyGovernanceVersionEntity> findByPolicyIdOrderByCreatedAtDescIdDesc(String policyId);
    Optional<PolicyGovernanceVersionEntity> findTopByPolicyIdOrderByVersionNumberDesc(String policyId);
}
