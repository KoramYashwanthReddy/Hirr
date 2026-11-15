package com.hyrrapp.modules.support.triage.repository;

import com.hyrrapp.modules.support.triage.entity.TicketClassificationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TicketClassificationRepository extends JpaRepository<TicketClassificationEntity, Long> {
    Optional<TicketClassificationEntity> findTopByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    Optional<TicketClassificationEntity> findTopByTicketIdOrderByCreatedAtDesc(Long ticketId);
    List<TicketClassificationEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    Page<TicketClassificationEntity> findByStatus(String status, Pageable pageable);
    long countByStatus(String status);
}

