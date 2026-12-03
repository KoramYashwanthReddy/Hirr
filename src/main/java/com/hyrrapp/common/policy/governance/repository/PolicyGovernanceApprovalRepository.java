package com.hyrrapp.common.policy.governance.repository;

import com.hyrrapp.common.policy.governance.entity.PolicyGovernanceApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PolicyGovernanceApprovalRepository extends JpaRepository<PolicyGovernanceApprovalEntity, Long> {
    List<PolicyGovernanceApprovalEntity> findByVersionIdOrderByExpiresAtDescIdDesc(String versionId);
    boolean existsByVersionIdAndApproverId(String versionId, Long approverId);
}
