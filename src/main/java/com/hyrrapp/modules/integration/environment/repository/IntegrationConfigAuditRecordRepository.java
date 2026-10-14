package com.hyrrapp.modules.integration.environment.repository;

import com.hyrrapp.modules.integration.environment.entity.IntegrationConfigAuditRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IntegrationConfigAuditRecordRepository extends JpaRepository<IntegrationConfigAuditRecord, Long> {

    List<IntegrationConfigAuditRecord> findByEnvironmentIdOrderByCreatedAtDesc(Long environmentId);

    List<IntegrationConfigAuditRecord> findByInstanceIdOrderByCreatedAtDesc(Long instanceId);

    Page<IntegrationConfigAuditRecord> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<IntegrationConfigAuditRecord> findTop50ByOrderByCreatedAtDesc();
}
