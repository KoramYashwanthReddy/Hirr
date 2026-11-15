package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.IncidentTimelineEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentTimelineRepository extends JpaRepository<IncidentTimelineEntryEntity, Long> {

    List<IncidentTimelineEntryEntity> findByIncidentReferenceOrderByCreatedAtAsc(String incidentReference);

    long countByIncidentReference(String incidentReference);
}

