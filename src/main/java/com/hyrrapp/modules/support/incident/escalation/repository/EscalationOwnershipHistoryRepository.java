package com.hyrrapp.modules.support.incident.escalation.repository;

import com.hyrrapp.modules.support.incident.escalation.entity.EscalationOwnershipHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EscalationOwnershipHistoryRepository extends JpaRepository<EscalationOwnershipHistoryEntity, Long> {

    List<EscalationOwnershipHistoryEntity> findByEscalationIdOrderByAssignedAtDesc(Long escalationId);

    List<EscalationOwnershipHistoryEntity> findByNewOwnerIdAndIsAcknowledgedFalse(String newOwnerId);
}

