package com.hyrrapp.modules.support.incident.escalation.repository;

import com.hyrrapp.modules.support.incident.escalation.entity.EscalationDeadlineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EscalationDeadlineRepository extends JpaRepository<EscalationDeadlineEntity, Long> {

    List<EscalationDeadlineEntity> findByEscalationIdOrderByTargetDeadlineAtAsc(Long escalationId);

    Optional<EscalationDeadlineEntity> findByEscalationIdAndDeadlineType(Long escalationId, String deadlineType);

    List<EscalationDeadlineEntity> findByStatus(String status);
}

