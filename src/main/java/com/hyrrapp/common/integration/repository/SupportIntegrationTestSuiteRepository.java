package com.hyrrapp.common.integration.repository;

import com.hyrrapp.common.integration.entity.SupportIntegrationTestSuiteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportIntegrationTestSuiteRepository extends JpaRepository<SupportIntegrationTestSuiteEntity, Long> {
    Optional<SupportIntegrationTestSuiteEntity> findBySuiteId(String suiteId);
    List<SupportIntegrationTestSuiteEntity> findAllByOrderByStartedAtDesc();
    List<SupportIntegrationTestSuiteEntity> findTop10ByOrderByStartedAtDesc();
    long countByStatus(String status);
}

