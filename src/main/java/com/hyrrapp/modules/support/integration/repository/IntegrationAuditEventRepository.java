package com.hyrrapp.modules.support.integration.repository;

import com.hyrrapp.modules.support.integration.entity.IntegrationAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("supportIntegrationAuditEventRepository")
public interface IntegrationAuditEventRepository extends JpaRepository<IntegrationAuditEventEntity, String> {
    List<IntegrationAuditEventEntity> findByIntegrationIdOrderByCreatedAtDesc(String integrationId);
}

