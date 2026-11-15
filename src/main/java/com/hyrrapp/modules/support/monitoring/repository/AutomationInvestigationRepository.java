package com.hyrrapp.modules.support.monitoring.repository;

import com.hyrrapp.modules.support.monitoring.entity.AutomationInvestigationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository("supportAutomationInvestigationRepository")
public interface AutomationInvestigationRepository extends JpaRepository<AutomationInvestigationEntity, String> {
    Optional<AutomationInvestigationEntity> findBySourceModuleAndSourceRecordId(String sourceModule, String sourceRecordId);
    Page<AutomationInvestigationEntity> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
    Page<AutomationInvestigationEntity> findByFailureCategoryOrderByCreatedAtDesc(String failureCategory, Pageable pageable);
    Page<AutomationInvestigationEntity> findByTenantIdOrderByCreatedAtDesc(Long tenantId, Pageable pageable);
    Page<AutomationInvestigationEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<AutomationInvestigationEntity> findByCorrelationId(String correlationId);
    long countByStatus(String status);
}

