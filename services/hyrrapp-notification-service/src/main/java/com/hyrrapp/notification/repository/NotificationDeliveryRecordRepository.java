package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationDeliveryRecordRepository extends JpaRepository<NotificationDeliveryRecord, Long> {

    Page<NotificationDeliveryRecord> findByUserId(Long userId, Pageable pageable);

    Optional<NotificationDeliveryRecord> findByIdempotencyKey(String idempotencyKey);

    Optional<NotificationDeliveryRecord> findByProviderMessageId(String providerMessageId);

    Page<NotificationDeliveryRecord> findByStatus(NotificationDeliveryRecord.DeliveryStatus status, Pageable pageable);

    Page<NotificationDeliveryRecord> findByChannel(NotificationChannel channel, Pageable pageable);

    List<NotificationDeliveryRecord> findByStatusAndAttemptCountLessThan(
            NotificationDeliveryRecord.DeliveryStatus status, int maxAttempts);

    @Query("SELECT r FROM NotificationDeliveryRecord r WHERE " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:channel IS NULL OR r.channel = :channel) AND " +
           "(:search IS NULL OR LOWER(r.recipientEmail) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(r.subject) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<NotificationDeliveryRecord> filterDeliveries(
            @Param("search") String search,
            @Param("status") NotificationDeliveryRecord.DeliveryStatus status,
            @Param("channel") NotificationChannel channel,
            Pageable pageable);

    long countByStatus(NotificationDeliveryRecord.DeliveryStatus status);

    @Query("SELECT r FROM NotificationDeliveryRecord r WHERE r.createdAt < :cutoff ORDER BY r.createdAt ASC")
    List<NotificationDeliveryRecord> findDeliveryRecordsEligibleForRetentionPurge(
            @Param("cutoff") LocalDateTime cutoff,
            Pageable pageable);

    long countByCreatedAtBetween(LocalDateTime from, LocalDateTime to);

    long countByStatusAndCreatedAtBetween(NotificationDeliveryRecord.DeliveryStatus status, LocalDateTime from, LocalDateTime to);

    long countByChannelAndStatusAndCreatedAtBetween(
            NotificationChannel channel,
            NotificationDeliveryRecord.DeliveryStatus status,
            LocalDateTime from,
            LocalDateTime to);

    @Query("SELECT r FROM NotificationDeliveryRecord r WHERE r.status IN :statuses AND r.createdAt BETWEEN :from AND :to ORDER BY r.createdAt DESC")
    Page<NotificationDeliveryRecord> findByStatusesAndCreatedAtBetween(
            @Param("statuses") Collection<NotificationDeliveryRecord.DeliveryStatus> statuses,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    @Query("SELECT MIN(r.createdAt) FROM NotificationDeliveryRecord r WHERE r.status = com.hyrrapp.notification.entity.NotificationDeliveryRecord$DeliveryStatus.QUEUED")
    Optional<LocalDateTime> findOldestQueuedCreatedAt();
}
