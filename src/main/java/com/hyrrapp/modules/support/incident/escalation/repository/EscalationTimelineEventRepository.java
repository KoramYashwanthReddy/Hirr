package com.hyrrapp.modules.support.incident.escalation.repository;

import com.hyrrapp.modules.support.incident.escalation.entity.EscalationTimelineEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EscalationTimelineEventRepository extends JpaRepository<EscalationTimelineEventEntity, Long> {

    List<EscalationTimelineEventEntity> findByEscalationIdOrderByCreatedAtDesc(Long escalationId);
}

