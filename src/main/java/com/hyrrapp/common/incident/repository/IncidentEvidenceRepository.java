package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.IncidentEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentEvidenceRepository extends JpaRepository<IncidentEvidenceEntity, Long> {

    Optional<IncidentEvidenceEntity> findByEvidenceId(String evidenceId);

    List<IncidentEvidenceEntity> findByIncidentReferenceOrderByCollectedAtDesc(String incidentReference);

    long countByIncidentReference(String incidentReference);
}

