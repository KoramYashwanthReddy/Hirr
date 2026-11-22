package com.hyrrapp.modules.support.ticket.service;

import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketAuditEntity;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketAuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Persists security audit events independently so caller rollback cannot erase evidence. */
@Service
@RequiredArgsConstructor
public class SupportTicketAuditWriter {
    private final SupportTicketAuditRepository auditRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void writeSecurityEvent(SupportTicketAuditEntity event) {
        auditRepository.save(event);
    }
}
