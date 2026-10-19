package com.hyrrapp.modules.billing.organization;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TenantDiagnosticsLogRepository extends JpaRepository<TenantDiagnosticsLogEntity, Long> {

    List<TenantDiagnosticsLogEntity> findByStatusOrderByDetectedAtDesc(String status);

    List<TenantDiagnosticsLogEntity> findByCompanyIdOrderByDetectedAtDesc(Long companyId);

    List<TenantDiagnosticsLogEntity> findBySeverityOrderByDetectedAtDesc(DiagnosticsSeverity severity);

    long countByStatus(String status);

    long countBySeverityAndStatus(DiagnosticsSeverity severity, String status);
}
