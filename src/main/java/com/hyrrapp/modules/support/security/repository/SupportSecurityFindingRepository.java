package com.hyrrapp.modules.support.security.repository;

import com.hyrrapp.modules.support.security.entity.SupportSecurityFindingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportSecurityFindingRepository extends JpaRepository<SupportSecurityFindingEntity, Long> {

    Optional<SupportSecurityFindingEntity> findByFindingId(String findingId);

    List<SupportSecurityFindingEntity> findByStatusOrderBySeverityAsc(String status);

    List<SupportSecurityFindingEntity> findBySeverityOrderByFindingIdAsc(String severity);

    long countByStatus(String status);

    long countBySeverity(String severity);
}

