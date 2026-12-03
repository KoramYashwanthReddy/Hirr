package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.EnforcementDiscrepancyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EnforcementDiscrepancyRepository extends JpaRepository<EnforcementDiscrepancyEntity, String> {
    Optional<EnforcementDiscrepancyEntity> findByDedupKey(String dedupKey);
    List<EnforcementDiscrepancyEntity> findByDomainIdOrderByUpdatedAtDescIdDesc(String domainId);
    List<EnforcementDiscrepancyEntity> findByCompanyIdOrderByUpdatedAtDescIdDesc(Long companyId);
    List<EnforcementDiscrepancyEntity> findAllByOrderByUpdatedAtDescIdDesc();
    long countByDomainIdAndSeverityAndLifecycleStateNotIn(String domainId, String severity, List<String> closedStates);
}
