package com.hyrrapp.modules.support.ticket.history.persistence.repository;

import com.hyrrapp.modules.support.ticket.history.persistence.entity.SupportTicketResolutionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupportTicketResolutionRepository extends JpaRepository<SupportTicketResolutionEntity, Long> {
    long countByPublicReferenceIgnoreCase(String publicReference);
    List<SupportTicketResolutionEntity> findByPublicReferenceIgnoreCaseOrderByResolutionVersionDesc(String publicReference);
}
