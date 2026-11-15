package com.hyrrapp.modules.support.incident.impact.repository;

import com.hyrrapp.modules.support.incident.impact.entity.IncidentResponseRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentResponseRequestRepository extends JpaRepository<IncidentResponseRequestEntity, Long> {

    List<IncidentResponseRequestEntity> findByIncidentIdOrderByCreatedAtDesc(Long incidentId);

    Optional<IncidentResponseRequestEntity> findByRequestReference(String requestReference);

    List<IncidentResponseRequestEntity> findByDepartmentParticipationId(Long departmentParticipationId);

    long countByIncidentId(Long incidentId);

    long countByIncidentIdAndStatus(Long incidentId, String status);

    @Query("SELECT COUNT(r) FROM IncidentResponseRequestEntity r WHERE r.incidentId = :incidentId AND r.status IN ('PENDING', 'ACKNOWLEDGED', 'IN_PROGRESS')")
    long countActiveByIncidentId(@Param("incidentId") Long incidentId);

    @Query("SELECT COUNT(r) FROM IncidentResponseRequestEntity r WHERE r.incidentId = :incidentId AND r.status = 'BLOCKED'")
    long countBlockedByIncidentId(@Param("incidentId") Long incidentId);

    @Query("SELECT COUNT(r) FROM IncidentResponseRequestEntity r WHERE r.incidentId = :incidentId AND r.status != 'COMPLETED' AND r.status != 'CANCELLED' AND r.dueAt IS NOT NULL AND r.dueAt < :now")
    long countOverdueByIncidentId(@Param("incidentId") Long incidentId, @Param("now") LocalDateTime now);

    @Query("SELECT COUNT(r) FROM IncidentResponseRequestEntity r WHERE r.status = 'BLOCKED'")
    long countBlockedOverall();

    @Query("SELECT COUNT(r) FROM IncidentResponseRequestEntity r WHERE r.status != 'COMPLETED' AND r.status != 'CANCELLED' AND r.dueAt IS NOT NULL AND r.dueAt < :now")
    long countOverdueOverall(@Param("now") LocalDateTime now);
}

