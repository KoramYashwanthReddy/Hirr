package com.hyrrapp.modules.integration.repository;

import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IntegrationActivityLogRepository extends JpaRepository<IntegrationActivityLog, Long> {

    List<IntegrationActivityLog> findByInstanceIdOrderByCreatedAtDesc(Long instanceId);

    List<IntegrationActivityLog> findByInstanceIdInAndCreatedAtBetween(java.util.Collection<Long> instanceIds, java.time.LocalDateTime from, java.time.LocalDateTime to);

    List<IntegrationActivityLog> findByInstanceIdAndCreatedAtBetween(Long instanceId, java.time.LocalDateTime from, java.time.LocalDateTime to);

    List<IntegrationActivityLog> findByPerformedByOrderByCreatedAtDesc(String performedBy);

    List<IntegrationActivityLog> findTop50ByOrderByCreatedAtDesc();
}
