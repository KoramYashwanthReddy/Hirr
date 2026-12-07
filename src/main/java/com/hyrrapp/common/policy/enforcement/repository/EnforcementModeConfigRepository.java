package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.EnforcementModeConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

@Repository
public interface EnforcementModeConfigRepository extends JpaRepository<EnforcementModeConfigEntity, String> {
    Optional<EnforcementModeConfigEntity> findByScopeKey(String scopeKey);
    List<EnforcementModeConfigEntity> findByScopeKeyIn(Collection<String> scopeKeys);
    List<EnforcementModeConfigEntity> findByDomainIdOrderByUpdatedAtDesc(String domainId);
    List<EnforcementModeConfigEntity> findByCompanyIdOrderByUpdatedAtDesc(Long companyId);
    List<EnforcementModeConfigEntity> findAllByOrderByDomainIdAscScopeKeyAsc();
}
