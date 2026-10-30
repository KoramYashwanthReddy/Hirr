package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.ConsumerInboxEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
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
    List<ConsumerInboxEntity> findByStatusAndLeaseUntilBefore(String status, java.time.LocalDateTime cutoff);

    // Module 16 — Consumer Inbox Retention Purge (Strictly deletes only PROCESSED/COMPLETED inbox records older than cutoff)
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM ConsumerInboxEntity c WHERE c.status IN ('PROCESSED', 'COMPLETED') AND c.processedAt < :cutoff")
    int deleteByStatusAndProcessedAtBefore(@org.springframework.data.repository.query.Param("cutoff") java.time.LocalDateTime cutoff);

    // Module 30 — Operational Monitoring & Quarantine Management
    Page<ConsumerInboxEntity> findByStatusIn(Collection<String> statuses, Pageable pageable);

    Page<ConsumerInboxEntity> findByTenantIdAndStatusIn(String tenantId, Collection<String> statuses, Pageable pageable);

    Optional<ConsumerInboxEntity> findByIdAndTenantId(Long id, String tenantId);
}
