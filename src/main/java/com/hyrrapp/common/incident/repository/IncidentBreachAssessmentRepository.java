package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.IncidentBreachAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IncidentBreachAssessmentRepository extends JpaRepository<IncidentBreachAssessmentEntity, Long> {

    Optional<IncidentBreachAssessmentEntity> findByAssessmentId(String assessmentId);

    Optional<IncidentBreachAssessmentEntity> findByIncidentReference(String incidentReference);

    long countByBreachStatus(String breachStatus);
}

