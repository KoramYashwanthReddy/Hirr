package com.hyrrapp.modules.support.incident.impact.repository;

import com.hyrrapp.modules.support.incident.impact.entity.IncidentImpactEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentImpactEvidenceRepository extends JpaRepository<IncidentImpactEvidenceEntity, Long> {

    List<IncidentImpactEvidenceEntity> findByAssessmentIdOrderByCreatedAtAsc(Long assessmentId);

    long countByAssessmentId(Long assessmentId);
}

