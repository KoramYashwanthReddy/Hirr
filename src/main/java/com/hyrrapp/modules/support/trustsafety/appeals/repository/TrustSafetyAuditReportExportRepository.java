package com.hyrrapp.modules.support.trustsafety.appeals.repository;

import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAuditReportExportEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TrustSafetyAuditReportExportRepository extends JpaRepository<TrustSafetyAuditReportExportEntity, Long> {

    Optional<TrustSafetyAuditReportExportEntity> findByExportReference(String exportReference);

    Page<TrustSafetyAuditReportExportEntity> findByReportType(String reportType, Pageable pageable);
}

