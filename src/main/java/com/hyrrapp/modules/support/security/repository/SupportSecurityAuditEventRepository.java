package com.hyrrapp.modules.support.security.repository;

import com.hyrrapp.modules.support.security.entity.SupportSecurityAuditEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportSecurityAuditEventRepository extends JpaRepository<SupportSecurityAuditEventEntity, Long> {

    Optional<SupportSecurityAuditEventEntity> findByEventId(String eventId);

    List<SupportSecurityAuditEventEntity> findTop50ByOrderByCreatedAtDesc();

    Page<SupportSecurityAuditEventEntity> findByCompanyScopeOrderByCreatedAtDesc(String companyScope, Pageable pageable);

    Page<SupportSecurityAuditEventEntity> findByEventTypeOrderByCreatedAtDesc(String eventType, Pageable pageable);

    Page<SupportSecurityAuditEventEntity> findBySeverityOrderByCreatedAtDesc(String severity, Pageable pageable);

    long countBySeverity(String severity);

    long countByStatus(String status);
}

