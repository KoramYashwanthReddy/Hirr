package com.hyrrapp.modules.support.security.operations.repository;

import com.hyrrapp.modules.support.security.operations.entity.SupportIncidentActionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportIncidentActionRepository extends JpaRepository<SupportIncidentActionEntity, Long> {

    Optional<SupportIncidentActionEntity> findByActionReference(String actionReference);

    List<SupportIncidentActionEntity> findByIncidentReferenceOrderByCreatedAtDesc(String incidentReference);

    List<SupportIncidentActionEntity> findByExecutionStatus(String executionStatus);
}

