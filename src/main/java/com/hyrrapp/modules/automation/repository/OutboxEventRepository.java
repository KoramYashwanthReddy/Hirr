package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    Optional<OutboxEvent> findByEventId(String eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OutboxEvent> findWithLockByEventId(String eventId);

    Optional<OutboxEvent> findByEventIdAndClaimToken(String eventId, String claimToken);

    List<OutboxEvent> findByStatusAndClaimUntilBefore(OutboxStatus status, LocalDateTime claimUntil);

    List<OutboxEvent> findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(OutboxStatus status, LocalDateTime availableAt, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OutboxEvent o WHERE o.status = :status AND o.availableAt <= :availableAt AND (o.claimUntil IS NULL OR o.claimUntil < :availableAt) ORDER BY o.availableAt ASC")
    List<OutboxEvent> findPendingForClaimWithLock(@Param("status") OutboxStatus status,
                                                  @Param("availableAt") LocalDateTime availableAt,
                                                  Pageable pageable);

    Page<OutboxEvent> findByEventTypeOrderByCreatedAtDesc(EventType eventType, Pageable pageable);

    boolean existsByEventTypeAndAggregateTypeAndAggregateId(EventType eventType, String aggregateType, Long aggregateId);

    Page<OutboxEvent> findByStatusOrderByCreatedAtDesc(OutboxStatus status, Pageable pageable);

    // Module 22 — user-scoped event history (owner isolation enforced at repository layer)
    Page<OutboxEvent> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<OutboxEvent> findByUserIdAndEventTypeOrderByCreatedAtDesc(Long userId, EventType eventType, Pageable pageable);

    Page<OutboxEvent> findByUserIdAndStatusOrderByCreatedAtDesc(Long userId, OutboxStatus status, Pageable pageable);

    Optional<OutboxEvent> findByEventIdAndUserId(String eventId, Long userId);

    // Module 23 — event bus health and backlog monitoring
    long countByUserIdAndStatus(Long userId, OutboxStatus status);

    Optional<OutboxEvent> findFirstByUserIdAndStatusInOrderByCreatedAtAsc(Long userId, java.util.Collection<OutboxStatus> statuses);

    java.util.List<OutboxEvent> findByUserIdAndCreatedAtAfter(Long userId, LocalDateTime after);

    java.util.List<OutboxEvent> findByUserIdAndCreatedAtBetween(Long userId, LocalDateTime from, LocalDateTime to);

    java.util.List<OutboxEvent> findByUserIdAndEventTypeAndCreatedAtBetween(Long userId, EventType eventType, LocalDateTime from, LocalDateTime to);

    // Module 38 — Transactional Outbox & Reliable Publishing Engine
    Page<OutboxEvent> findByTenantIdOrderByCreatedAtDesc(String tenantId, Pageable pageable);

    Page<OutboxEvent> findByTenantIdAndStatusOrderByCreatedAtDesc(String tenantId, OutboxStatus status, Pageable pageable);

    Page<OutboxEvent> findByTenantIdAndEventTypeOrderByCreatedAtDesc(String tenantId, EventType eventType, Pageable pageable);

    long countByStatus(OutboxStatus status);

    long countByTenantIdAndStatus(String tenantId, OutboxStatus status);

    Optional<OutboxEvent> findFirstByStatusOrderByCreatedAtAsc(OutboxStatus status);

    List<OutboxEvent> findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(OutboxStatus status, LocalDateTime availableAt, Pageable pageable);

    List<OutboxEvent> findByStatusAndAvailableAtBeforeAndClaimUntilBeforeOrderByAvailableAtAsc(OutboxStatus status, LocalDateTime availableAt, LocalDateTime claimUntil, Pageable pageable);

    // Module 16 — Outbox Retention Purge (Strictly deletes only PROCESSED events older than cutoff)
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM OutboxEvent o WHERE o.status = :status AND o.processedAt < :cutoff")
    int deleteByStatusAndProcessedAtBefore(@Param("status") OutboxStatus status,
                                          @Param("cutoff") LocalDateTime cutoff);
}
