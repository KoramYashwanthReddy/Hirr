package com.hyrrapp.modules.superadmin.operations.repository;

import com.hyrrapp.modules.superadmin.operations.entity.AdminIncidentEntity;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentLifecycleStatus;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentSeverity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AdminIncidentRepository extends JpaRepository<AdminIncidentEntity, Long> {

    Optional<AdminIncidentEntity> findByIncidentId(String incidentId);

    Page<AdminIncidentEntity> findByStatusOrderByCreatedAtDesc(IncidentLifecycleStatus status, Pageable pageable);

    Page<AdminIncidentEntity> findBySeverityOrderByCreatedAtDesc(IncidentSeverity severity, Pageable pageable);

    Page<AdminIncidentEntity> findByStatusAndSeverityOrderByCreatedAtDesc(IncidentLifecycleStatus status, IncidentSeverity severity, Pageable pageable);

    @Query("SELECT i FROM AdminIncidentEntity i WHERE " +
           "(:status IS NULL OR i.status = :status) AND " +
           "(:severity IS NULL OR i.severity = :severity) AND " +
           "(:service IS NULL OR LOWER(i.affectedService) LIKE LOWER(CONCAT('%', :service, '%'))) " +
           "ORDER BY i.createdAt DESC")
    Page<AdminIncidentEntity> searchIncidents(
            @Param("status") IncidentLifecycleStatus status,
            @Param("severity") IncidentSeverity severity,
            @Param("service") String service,
            Pageable pageable);

    long countByStatus(IncidentLifecycleStatus status);

    long countBySeverityAndStatusNotIn(IncidentSeverity severity, List<IncidentLifecycleStatus> closedStatuses);
}

