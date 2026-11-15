package com.hyrrapp.modules.support.incident.impact.repository;

import com.hyrrapp.modules.support.incident.impact.entity.IncidentImpactAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentImpactAssessmentRepository extends JpaRepository<IncidentImpactAssessmentEntity, Long> {

    Optional<IncidentImpactAssessmentEntity> findByIncidentId(Long incidentId);

    Optional<IncidentImpactAssessmentEntity> findByAssessmentReference(String assessmentReference);

    boolean existsByIncidentId(Long incidentId);

    long countByStatus(String status);

    long countByIsUserCountUnknownTrue();

    @Query("SELECT COUNT(a) FROM IncidentImpactAssessmentEntity a WHERE a.status = 'REQUIRES_REASSESSMENT'")
    long countRequiringReassessment();

    @Query("SELECT COUNT(a) FROM IncidentImpactAssessmentEntity a WHERE a.status = 'PRELIMINARY'")
    long countPreliminary();

    @Query("SELECT COUNT(a) FROM IncidentImpactAssessmentEntity a WHERE a.status = 'IN_PROGRESS' OR a.status = 'PRELIMINARY'")
    long countActiveAssessments();
}

