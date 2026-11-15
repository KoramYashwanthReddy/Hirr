package com.hyrrapp.modules.support.incident.impact.repository;

import com.hyrrapp.modules.support.incident.impact.entity.IncidentImpactDimensionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentImpactDimensionRepository extends JpaRepository<IncidentImpactDimensionEntity, Long> {

    List<IncidentImpactDimensionEntity> findByAssessmentIdOrderByCreatedAtAsc(Long assessmentId);

    long countByAssessmentId(Long assessmentId);
}

