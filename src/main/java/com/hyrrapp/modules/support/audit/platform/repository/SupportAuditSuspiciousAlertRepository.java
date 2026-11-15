package com.hyrrapp.modules.support.audit.platform.repository;

import com.hyrrapp.modules.support.audit.platform.entity.SupportAuditSuspiciousAlertEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAuditSuspiciousAlertRepository extends JpaRepository<SupportAuditSuspiciousAlertEntity, Long> {

    Optional<SupportAuditSuspiciousAlertEntity> findByAlertId(String alertId);

    List<SupportAuditSuspiciousAlertEntity> findByStatus(String status);

    List<SupportAuditSuspiciousAlertEntity> findByCompanyScope(String companyScope);

    List<SupportAuditSuspiciousAlertEntity> findByStatusAndCompanyScope(String status, String companyScope);

    List<SupportAuditSuspiciousAlertEntity> findBySeverity(String severity);

    List<SupportAuditSuspiciousAlertEntity> findAllByOrderByCreatedAtDesc();
}

