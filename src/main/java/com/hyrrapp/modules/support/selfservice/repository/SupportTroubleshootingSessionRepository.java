package com.hyrrapp.modules.support.selfservice.repository;

import com.hyrrapp.modules.support.selfservice.entity.SupportTroubleshootingSessionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTroubleshootingSessionRepository extends JpaRepository<SupportTroubleshootingSessionEntity, Long> {

    Optional<SupportTroubleshootingSessionEntity> findBySessionId(String sessionId);

    boolean existsBySessionId(String sessionId);

    List<SupportTroubleshootingSessionEntity> findByUserIdOrderByLastActivityAtDesc(Long userId);

    Page<SupportTroubleshootingSessionEntity> findByUserIdOrderByLastActivityAtDesc(Long userId, Pageable pageable);

    List<SupportTroubleshootingSessionEntity> findByFlowId(String flowId);

    Optional<SupportTroubleshootingSessionEntity> findByTicketReference(String ticketReference);

    long countBySessionStatus(String sessionStatus);

    long countByFinalOutcome(String finalOutcome);

    @Query("SELECT COUNT(s) FROM SupportTroubleshootingSessionEntity s WHERE s.ticketReference IS NOT NULL")
    long countEscalatedWithTicket();
}

