package com.hyrrapp.common.policy.governance.repository;

import com.hyrrapp.common.policy.governance.entity.PolicyGovernanceReleaseEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PolicyGovernanceReleaseRepository extends JpaRepository<PolicyGovernanceReleaseEntity, String> {
    Optional<PolicyGovernanceReleaseEntity> findByCompanyIdAndState(Long companyId, String state);
    Optional<PolicyGovernanceReleaseEntity> findTopByCompanyIdOrderBySequenceNumberDesc(Long companyId);
    Optional<PolicyGovernanceReleaseEntity> findTopByOrderBySequenceNumberDesc();
    List<PolicyGovernanceReleaseEntity> findByCompanyIdOrderBySequenceNumberDesc(Long companyId);
}
