package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.IncidentRemediationTaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentRemediationTaskRepository extends JpaRepository<IncidentRemediationTaskEntity, Long> {

    Optional<IncidentRemediationTaskEntity> findByTaskId(String taskId);

    List<IncidentRemediationTaskEntity> findByIncidentReferenceOrderByCreatedAtDesc(String incidentReference);

    long countByIncidentReferenceAndStatus(String incidentReference, String status);
}

