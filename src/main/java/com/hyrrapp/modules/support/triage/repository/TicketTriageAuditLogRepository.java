package com.hyrrapp.modules.support.triage.repository;

import com.hyrrapp.modules.support.triage.entity.TicketTriageAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TicketTriageAuditLogRepository extends JpaRepository<TicketTriageAuditLogEntity, Long> {
    List<TicketTriageAuditLogEntity> findTop50ByOrderByCreatedAtDesc();
    List<TicketTriageAuditLogEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    Page<TicketTriageAuditLogEntity> findByActionType(String actionType, Pageable pageable);
}

