package com.hyrrapp.modules.integration.alerts.repository;

import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertNotificationLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IntegrationAlertNotificationLogRepository extends JpaRepository<IntegrationAlertNotificationLog, Long> {

    List<IntegrationAlertNotificationLog> findByIncidentIdOrderBySentAtDesc(Long incidentId);

    Page<IntegrationAlertNotificationLog> findByUserIdOrderBySentAtDesc(Long userId, Pageable pageable);
}
