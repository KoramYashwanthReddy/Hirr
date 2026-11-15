package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.IncidentEventLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentEventLinkRepository extends JpaRepository<IncidentEventLinkEntity, Long> {

    List<IncidentEventLinkEntity> findByIncidentReferenceOrderByLinkedAtDesc(String incidentReference);

    List<IncidentEventLinkEntity> findByEventId(String eventId);

    long countByIncidentReference(String incidentReference);
}

