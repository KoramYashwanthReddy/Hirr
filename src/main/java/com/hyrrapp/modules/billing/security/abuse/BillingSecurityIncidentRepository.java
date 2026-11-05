package com.hyrrapp.modules.billing.security.abuse;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillingSecurityIncidentRepository extends JpaRepository<BillingSecurityIncidentEntity, Long> {

    Optional<BillingSecurityIncidentEntity> findByIncidentId(String incidentId);

    @Query("SELECT i FROM BillingSecurityIncidentEntity i WHERE " +
            "(:status IS NULL OR i.status = :status) AND " +
            "(:severity IS NULL OR i.severity = :severity) AND " +
            "(:incidentType IS NULL OR i.incidentType = :incidentType) AND " +
            "(:tenantId IS NULL OR i.tenantId = :tenantId) AND " +
            "(:startDate IS NULL OR i.createdAt >= :startDate) AND " +
            "(:endDate IS NULL OR i.createdAt <= :endDate) " +
            "ORDER BY i.createdAt DESC")
    Page<BillingSecurityIncidentEntity> searchIncidents(
            @Param("status") String status,
            @Param("severity") String severity,
            @Param("incidentType") String incidentType,
            @Param("tenantId") String tenantId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );

    @Query("SELECT i FROM BillingSecurityIncidentEntity i WHERE " +
            "i.incidentType = :incidentType AND " +
            "((:actorId IS NOT NULL AND i.actorId = :actorId) OR (:clientIp IS NOT NULL AND i.clientIp = :clientIp)) AND " +
            "i.status IN ('NEW', 'INVESTIGATING') AND " +
            "i.lastObservedAt >= :since " +
            "ORDER BY i.lastObservedAt DESC")
    List<BillingSecurityIncidentEntity> findRecentActiveIncidents(
            @Param("incidentType") String incidentType,
            @Param("actorId") String actorId,
            @Param("clientIp") String clientIp,
            @Param("since") LocalDateTime since
    );

    long countByStatus(String status);

    long countBySeverity(String severity);

    @Query("SELECT i.severity, COUNT(i) FROM BillingSecurityIncidentEntity i GROUP BY i.severity")
    List<Object[]> countGroupedBySeverity();
}

