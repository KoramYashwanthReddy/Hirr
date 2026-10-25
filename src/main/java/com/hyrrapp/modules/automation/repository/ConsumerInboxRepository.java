package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ConsumerInboxRepository extends JpaRepository<ConsumerInboxEntity, Long> {

    boolean existsByEventIdAndConsumerName(String eventId, String consumerName);

    Optional<ConsumerInboxEntity> findByEventIdAndConsumerName(String eventId, String consumerName);

    long countByConsumerName(String consumerName);

    long countByTenantId(String tenantId);

    long countByStatus(String status);

    long countByConsumerNameAndStatus(String consumerName, String status);

    // Module 21 — Aggregate Sequence & Ordering Query
    Optional<ConsumerInboxEntity> findTopByConsumerNameAndAggregateIdOrderByAggregateVersionDesc(String consumerName, String aggregateId);

    // Module 21 — Stale Claim & Crash Recovery Query
    java.util.List<ConsumerInboxEntity> findByStatusAndLeaseUntilBefore(String status, java.time.LocalDateTime cutoff);

    // Module 16 — Consumer Inbox Retention Purge (Strictly deletes only PROCESSED inbox records older than cutoff)
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM ConsumerInboxEntity c WHERE c.status = 'PROCESSED' AND c.processedAt < :cutoff")
    int deleteByStatusAndProcessedAtBefore(@org.springframework.data.repository.query.Param("cutoff") java.time.LocalDateTime cutoff);
}
