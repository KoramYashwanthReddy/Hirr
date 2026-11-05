package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationConsumerInbox;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationConsumerInboxRepository extends JpaRepository<NotificationConsumerInbox, Long> {

    Optional<NotificationConsumerInbox> findByEventIdAndConsumerName(String eventId, String consumerName);

    boolean existsByEventIdAndConsumerName(String eventId, String consumerName);

    Optional<NotificationConsumerInbox> findTopByConsumerNameAndAggregateIdAndStatusOrderByAggregateVersionDesc(
            String consumerName, String aggregateId, String status);

    List<NotificationConsumerInbox> findByStatusAndLeaseUntilBefore(String status, LocalDateTime cutoff);

    @Modifying
    @Query("DELETE FROM NotificationConsumerInbox i WHERE i.status = 'PROCESSED' AND i.processedAt < :cutoff")
    int deleteProcessedBefore(@Param("cutoff") LocalDateTime cutoff);

    long countByStatus(String status);

    long countByCreatedAtBetween(LocalDateTime from, LocalDateTime to);

    long countByStatusAndCreatedAtBetween(String status, LocalDateTime from, LocalDateTime to);

    @Query("SELECT i FROM NotificationConsumerInbox i WHERE i.status IN :statuses AND i.createdAt BETWEEN :from AND :to ORDER BY i.createdAt DESC")
    Page<NotificationConsumerInbox> findByStatusesAndCreatedAtBetween(
            @Param("statuses") Collection<String> statuses,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    @Query("SELECT MIN(i.createdAt) FROM NotificationConsumerInbox i WHERE i.status IN :pendingStatuses")
    Optional<LocalDateTime> findOldestPendingCreatedAt(@Param("pendingStatuses") Collection<String> pendingStatuses);
}

