package com.hyrrapp.common.integration.repository;

import com.hyrrapp.common.integration.entity.SupportIntegrationTestAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportIntegrationTestAuditRepository extends JpaRepository<SupportIntegrationTestAuditEntity, Long> {
    List<SupportIntegrationTestAuditEntity> findBySuiteIdOrderByTimestampDesc(String suiteId);
    List<SupportIntegrationTestAuditEntity> findAllByOrderByTimestampDesc();
    List<SupportIntegrationTestAuditEntity> findTop20ByOrderByTimestampDesc();
}

