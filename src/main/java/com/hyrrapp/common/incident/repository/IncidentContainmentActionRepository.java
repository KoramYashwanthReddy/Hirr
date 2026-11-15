package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.IncidentContainmentActionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentContainmentActionRepository extends JpaRepository<IncidentContainmentActionEntity, Long> {

    Optional<IncidentContainmentActionEntity> findByActionId(String actionId);

    List<IncidentContainmentActionEntity> findByIncidentReferenceOrderByCreatedAtDesc(String incidentReference);

    List<IncidentContainmentActionEntity> findByStatusAndReversedFalse(String status);
}

