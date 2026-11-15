package com.hyrrapp.modules.support.triage.repository;

import com.hyrrapp.modules.support.triage.entity.TicketClassificationHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TicketClassificationHistoryRepository extends JpaRepository<TicketClassificationHistoryEntity, Long> {
    List<TicketClassificationHistoryEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<TicketClassificationHistoryEntity> findByClassificationIdOrderByCreatedAtDesc(Long classificationId);
}

