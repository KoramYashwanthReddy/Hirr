package com.hyrrapp.modules.support.incident.escalation.repository;

import com.hyrrapp.modules.support.incident.escalation.entity.EscalationInternalNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EscalationInternalNoteRepository extends JpaRepository<EscalationInternalNoteEntity, Long> {

    List<EscalationInternalNoteEntity> findByEscalationIdOrderByCreatedAtDesc(Long escalationId);

    List<EscalationInternalNoteEntity> findByComplaintIdOrderByCreatedAtDesc(Long complaintId);

    List<EscalationInternalNoteEntity> findByEscalationIdAndIsConfidentialFalseOrderByCreatedAtDesc(Long escalationId);

    List<EscalationInternalNoteEntity> findByComplaintIdAndIsConfidentialFalseOrderByCreatedAtDesc(Long complaintId);
}

