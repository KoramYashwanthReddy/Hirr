package com.hyrrapp.modules.integration.repository;

import com.hyrrapp.modules.integration.entity.IntegrationAuditRun;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationAuditRunRepository extends JpaRepository<IntegrationAuditRun, Long> {

    Optional<IntegrationAuditRun> findTopByOrderByCreatedAtDesc();

    List<IntegrationAuditRun> findTop10ByOrderByCreatedAtDesc();

    List<IntegrationAuditRun> findByExecutedByOrderByCreatedAtDesc(String executedBy);
}
