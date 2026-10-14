package com.hyrrapp.modules.integration.alerts.repository;

import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertIncident;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationAlertIncidentRepository extends JpaRepository<IntegrationAlertIncident, Long> {

    Optional<IntegrationAlertIncident> findByFingerprintAndStatusIn(String fingerprint, Collection<AlertStatus> statuses);

    Optional<IntegrationAlertIncident> findByIdAndUserId(Long id, Long userId);

    List<IntegrationAlertIncident> findByStatusIn(Collection<AlertStatus> statuses);

    @Query("SELECT i FROM IntegrationAlertIncident i WHERE (i.userId = :userId OR i.userId IS NULL) AND i.status IN :statuses")
    List<IntegrationAlertIncident> findAccessibleActive(@Param("userId") Long userId, @Param("statuses") Collection<AlertStatus> statuses);

    @Query("SELECT i FROM IntegrationAlertIncident i WHERE " +
            "(:isSuperAdmin = true OR i.userId = :userId OR i.userId IS NULL) AND " +
            "(:status IS NULL OR i.status = :status) AND " +
            "(:severity IS NULL OR i.severity = :severity) AND " +
            "(:componentType IS NULL OR i.componentType = :componentType) AND " +
            "(:from IS NULL OR i.lastDetectedAt >= :from) AND " +
            "(:to IS NULL OR i.lastDetectedAt <= :to)")
    Page<IntegrationAlertIncident> searchIncidents(
            @Param("isSuperAdmin") boolean isSuperAdmin,
            @Param("userId") Long userId,
            @Param("status") AlertStatus status,
            @Param("severity") AlertSeverity severity,
            @Param("componentType") String componentType,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable
    );

    @Query("SELECT COUNT(i) FROM IntegrationAlertIncident i WHERE (:isSuperAdmin = true OR i.userId = :userId OR i.userId IS NULL) AND i.status = :status")
    long countByStatus(@Param("isSuperAdmin") boolean isSuperAdmin, @Param("userId") Long userId, @Param("status") AlertStatus status);

    @Query("SELECT COUNT(i) FROM IntegrationAlertIncident i WHERE (:isSuperAdmin = true OR i.userId = :userId OR i.userId IS NULL) AND i.severity = :severity AND i.status IN :statuses")
    long countBySeverityAndStatusIn(
            @Param("isSuperAdmin") boolean isSuperAdmin,
            @Param("userId") Long userId,
            @Param("severity") AlertSeverity severity,
            @Param("statuses") Collection<AlertStatus> statuses
    );

    @Query("SELECT COUNT(i) FROM IntegrationAlertIncident i WHERE (:isSuperAdmin = true OR i.userId = :userId OR i.userId IS NULL) AND i.status = 'RESOLVED' AND i.resolvedAt >= :since")
    long countResolvedSince(@Param("isSuperAdmin") boolean isSuperAdmin, @Param("userId") Long userId, @Param("since") LocalDateTime since);
}
