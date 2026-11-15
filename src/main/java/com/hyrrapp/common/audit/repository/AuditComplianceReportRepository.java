package com.hyrrapp.common.audit.repository;

import com.hyrrapp.common.audit.entity.AuditComplianceReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuditComplianceReportRepository extends JpaRepository<AuditComplianceReportEntity, Long> {

    Optional<AuditComplianceReportEntity> findByReportId(String reportId);

    List<AuditComplianceReportEntity> findByReportType(String reportType);

    List<AuditComplianceReportEntity> findByCompanyId(Long companyId);

    List<AuditComplianceReportEntity> findAllByOrderByCreatedAtDesc();
}

