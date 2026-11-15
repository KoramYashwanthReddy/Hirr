package com.hyrrapp.modules.support.incident.impact.repository;

import com.hyrrapp.modules.support.incident.impact.entity.IncidentDepartmentParticipationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentDepartmentParticipationRepository extends JpaRepository<IncidentDepartmentParticipationEntity, Long> {

    List<IncidentDepartmentParticipationEntity> findByIncidentIdOrderByRequestedAtAsc(Long incidentId);

    Optional<IncidentDepartmentParticipationEntity> findByIncidentIdAndDepartmentName(Long incidentId, String departmentName);

    boolean existsByIncidentIdAndDepartmentName(Long incidentId, String departmentName);

    long countByIncidentId(Long incidentId);

    long countByIncidentIdAndStatus(Long incidentId, String status);

    @Query("SELECT COUNT(p) FROM IncidentDepartmentParticipationEntity p WHERE p.status = 'REQUESTED'")
    long countUnacknowledgedOverall();
}

