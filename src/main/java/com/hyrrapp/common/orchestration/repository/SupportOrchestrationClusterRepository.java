package com.hyrrapp.common.orchestration.repository;

import com.hyrrapp.common.orchestration.entity.SupportOrchestrationClusterEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportOrchestrationClusterRepository extends JpaRepository<SupportOrchestrationClusterEntity, Long> {
    Optional<SupportOrchestrationClusterEntity> findByClusterId(String clusterId);
    boolean existsByClusterId(String clusterId);
    List<SupportOrchestrationClusterEntity> findByEnvironment(String environment);
}

