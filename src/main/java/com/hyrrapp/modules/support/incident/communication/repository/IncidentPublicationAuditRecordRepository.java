package com.hyrrapp.modules.support.incident.communication.repository;

import com.hyrrapp.modules.support.incident.communication.entity.IncidentPublicationAuditRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentPublicationAuditRecordRepository extends JpaRepository<IncidentPublicationAuditRecordEntity, Long> {

    List<IncidentPublicationAuditRecordEntity> findByIncidentIdOrderByCreatedAtDesc(Long incidentId);

    List<IncidentPublicationAuditRecordEntity> findByCommunicationIdOrderByCreatedAtDesc(Long communicationId);

    Page<IncidentPublicationAuditRecordEntity> findByIncidentId(Long incidentId, Pageable pageable);
}

