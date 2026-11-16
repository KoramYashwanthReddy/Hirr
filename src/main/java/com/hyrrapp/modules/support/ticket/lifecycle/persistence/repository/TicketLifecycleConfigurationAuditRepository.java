package com.hyrrapp.modules.support.ticket.lifecycle.persistence.repository;

import com.hyrrapp.modules.support.ticket.lifecycle.persistence.entity.TicketLifecycleConfigurationAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketLifecycleConfigurationAuditRepository extends JpaRepository<TicketLifecycleConfigurationAuditEntity, Long> {
    Page<TicketLifecycleConfigurationAuditEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
