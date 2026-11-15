package com.hyrrapp.modules.support.analytics.executive.repository;

import com.hyrrapp.modules.support.analytics.executive.entity.SupportExecutiveExportAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportExecutiveExportAuditLogRepository extends JpaRepository<SupportExecutiveExportAuditLogEntity, Long> {

    List<SupportExecutiveExportAuditLogEntity> findByCompanyScopeOrderByCreatedAtDesc(String companyScope);

    List<SupportExecutiveExportAuditLogEntity> findByExportIdOrderByCreatedAtDesc(String exportId);

    List<SupportExecutiveExportAuditLogEntity> findTop50ByOrderByCreatedAtDesc();
}

