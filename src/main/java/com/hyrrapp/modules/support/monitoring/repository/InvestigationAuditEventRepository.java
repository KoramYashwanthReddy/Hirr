package com.hyrrapp.modules.support.monitoring.repository;

import com.hyrrapp.modules.support.monitoring.entity.InvestigationAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("supportInvestigationAuditEventRepository")
public interface InvestigationAuditEventRepository extends JpaRepository<InvestigationAuditEventEntity, String> {
    List<InvestigationAuditEventEntity> findByInvestigationIdOrderByCreatedAtDesc(String investigationId);
}

