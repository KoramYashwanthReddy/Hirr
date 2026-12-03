package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.EnforcementPointEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EnforcementPointRepository extends JpaRepository<EnforcementPointEntity, String> {
    List<EnforcementPointEntity> findByDomainIdOrderByIdAsc(String domainId);
    List<EnforcementPointEntity> findByMissingEnforcementTrueOrderByDomainIdAsc();
    List<EnforcementPointEntity> findAllByOrderByDomainIdAscIdAsc();
}
