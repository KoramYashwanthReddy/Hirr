package com.hyrrapp.common.integration.repository;

import com.hyrrapp.common.integration.entity.SupportIntegrationTestScenarioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportIntegrationTestScenarioRepository extends JpaRepository<SupportIntegrationTestScenarioEntity, Long> {
    Optional<SupportIntegrationTestScenarioEntity> findByScenarioId(String scenarioId);
    List<SupportIntegrationTestScenarioEntity> findBySuiteIdOrderByExecutedAtAsc(String suiteId);
    List<SupportIntegrationTestScenarioEntity> findByIntegrationBoundary(String integrationBoundary);
    long countByStatus(String status);
}

