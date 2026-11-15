package com.hyrrapp.modules.support.incident.escalation.repository;

import com.hyrrapp.modules.support.incident.escalation.entity.EscalationManagerialDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EscalationManagerialDecisionRepository extends JpaRepository<EscalationManagerialDecisionEntity, Long> {

    Optional<EscalationManagerialDecisionEntity> findByDecisionReference(String decisionReference);

    List<EscalationManagerialDecisionEntity> findByEscalationIdOrderByCreatedAtDesc(Long escalationId);

    List<EscalationManagerialDecisionEntity> findByComplaintIdOrderByCreatedAtDesc(Long complaintId);

    long countByDecisionStatus(String decisionStatus);
}

