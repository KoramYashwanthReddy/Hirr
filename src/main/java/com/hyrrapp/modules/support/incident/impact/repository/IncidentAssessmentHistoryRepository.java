package com.hyrrapp.modules.support.incident.impact.repository;

import com.hyrrapp.modules.support.incident.impact.entity.IncidentAssessmentHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentAssessmentHistoryRepository extends JpaRepository<IncidentAssessmentHistoryEntity, Long> {

    List<IncidentAssessmentHistoryEntity> findByAssessmentIdOrderByCreatedAtDesc(Long assessmentId);
}

