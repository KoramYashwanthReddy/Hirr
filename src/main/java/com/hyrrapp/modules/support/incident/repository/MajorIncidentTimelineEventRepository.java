package com.hyrrapp.modules.support.incident.repository;

import com.hyrrapp.modules.support.incident.entity.MajorIncidentTimelineEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MajorIncidentTimelineEventRepository extends JpaRepository<MajorIncidentTimelineEventEntity, Long> {

    List<MajorIncidentTimelineEventEntity> findByIncidentIdOrderByOccurredAtAsc(Long incidentId);

    List<MajorIncidentTimelineEventEntity> findByIncidentIdOrderByOccurredAtDesc(Long incidentId);
}

