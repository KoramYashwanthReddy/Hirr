package com.hyrrapp.modules.support.integration.repository;

import com.hyrrapp.modules.support.integration.entity.ExternalIntegrationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository("supportExternalIntegrationRepository")
public interface ExternalIntegrationRepository extends JpaRepository<ExternalIntegrationEntity, String> {
    Optional<ExternalIntegrationEntity> findByIntegrationKey(String integrationKey);
    List<ExternalIntegrationEntity> findByTenantId(Long tenantId);
    Page<ExternalIntegrationEntity> findByTenantIdOrderByCreatedAtDesc(Long tenantId, Pageable pageable);
    Page<ExternalIntegrationEntity> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);
    Page<ExternalIntegrationEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
    long countByStatus(String status);
}

