package com.hyrrapp.modules.support.incident.communication.repository;

import com.hyrrapp.modules.support.incident.communication.entity.IncidentCommunicationApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentCommunicationApprovalRepository extends JpaRepository<IncidentCommunicationApprovalEntity, Long> {

    List<IncidentCommunicationApprovalEntity> findByCommunicationIdOrderByDecidedAtDesc(Long communicationId);
}

