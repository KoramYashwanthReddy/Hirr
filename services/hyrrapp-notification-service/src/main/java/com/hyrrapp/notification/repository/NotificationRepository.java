package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByUserId(Long userId, Pageable pageable);

    Page<Notification> findByTenantIdAndUserId(Long tenantId, Long userId, Pageable pageable);

    @Query("SELECT n FROM Notification n WHERE n.userId = :userId AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId)")
    Page<Notification> findTenantSafeByUserId(@Param("userId") Long userId, @Param("tenantId") Long tenantId, Pageable pageable);

    @Query("SELECT n FROM Notification n WHERE n.userId = :userId AND n.status = :status AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId)")
    Page<Notification> findTenantSafeByUserIdAndStatus(@Param("userId") Long userId, @Param("status") NotificationStatus status, @Param("tenantId") Long tenantId, Pageable pageable);

    @Query("SELECT COUNT(n) FROM Notification n WHERE n.userId = :userId AND n.status = :status AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId)")
    long countTenantSafeByUserIdAndStatus(@Param("userId") Long userId, @Param("status") NotificationStatus status, @Param("tenantId") Long tenantId);

    @Query("SELECT n FROM Notification n WHERE n.id = :id AND n.userId = :userId AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId)")
    Optional<Notification> findTenantSafeByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId, @Param("tenantId") Long tenantId);

    Page<Notification> findByUserIdAndStatus(Long userId, NotificationStatus status, Pageable pageable);

    long countByUserIdAndStatus(Long userId, NotificationStatus status);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    Optional<Notification> findByIdAndTenantId(Long id, Long tenantId);

    Page<Notification> findByLifecycleStatus(NotificationLifecycleStatus lifecycleStatus, Pageable pageable);

    @Query("SELECT n FROM Notification n WHERE n.expiresAt IS NOT NULL AND n.expiresAt < :now AND n.lifecycleStatus IN :activeStatuses ORDER BY n.expiresAt ASC")
    List<Notification> findExpiredActiveNotifications(
            @Param("now") LocalDateTime now,
            @Param("activeStatuses") Collection<NotificationLifecycleStatus> activeStatuses,
            Pageable pageable);

    @Query("SELECT n FROM Notification n WHERE n.lifecycleStatus IN :terminalStatuses AND n.updatedAt < :cutoff ORDER BY n.updatedAt ASC")
    List<Notification> findNotificationsEligibleForRetentionPurge(
            @Param("terminalStatuses") Collection<NotificationLifecycleStatus> terminalStatuses,
            @Param("cutoff") LocalDateTime cutoff,
            Pageable pageable);

    Optional<Notification> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdAndUserId(Long id, Long userId);

    void deleteByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("UPDATE Notification n SET n.status = com.hyrrapp.notification.entity.NotificationStatus.READ, n.readAt = :now, n.updatedAt = :now WHERE n.userId = :userId AND n.status = com.hyrrapp.notification.entity.NotificationStatus.UNREAD AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId)")
    int markAllAsReadTenantSafe(@Param("userId") Long userId, @Param("tenantId") Long tenantId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE Notification n SET n.status = com.hyrrapp.notification.entity.NotificationStatus.READ, n.readAt = :now, n.updatedAt = :now WHERE n.userId = :userId AND n.status = com.hyrrapp.notification.entity.NotificationStatus.UNREAD")
    int markAllAsReadByUserId(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    @Modifying
    @Transactional
    @Query("UPDATE Notification n SET n.lifecycleStatus = :accepted, n.updatedAt = :now " +
            "WHERE n.userId = :userId AND n.lifecycleStatus = :pending")
    int releaseQuietHoursNotifications(
            @Param("userId") Long userId,
            @Param("pending") NotificationLifecycleStatus pending,
            @Param("accepted") NotificationLifecycleStatus accepted,
            @Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE Notification n SET n.status = com.hyrrapp.notification.entity.NotificationStatus.UNREAD, n.readAt = NULL, n.updatedAt = :now WHERE n.id = :id AND n.userId = :userId AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId)")
    int markAsUnreadTenantSafe(@Param("id") Long id, @Param("userId") Long userId, @Param("tenantId") Long tenantId, @Param("now") LocalDateTime now);

    @Query("SELECT n FROM Notification n WHERE n.userId = :userId " +
            "AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId) " +
            "AND (:status IS NULL OR n.status = :status) " +
            "AND (:types IS NULL OR n.type IN :types)")
    Page<Notification> findTenantSafeFiltered(
            @Param("userId") Long userId,
            @Param("tenantId") Long tenantId,
            @Param("status") NotificationStatus status,
            @Param("types") Collection<NotificationType> types,
            Pageable pageable);

    @Query("SELECT COUNT(n) FROM Notification n WHERE n.userId = :userId " +
            "AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId) " +
            "AND (:status IS NULL OR n.status = :status) " +
            "AND (:types IS NULL OR n.type IN :types)")
    long countTenantSafeFiltered(
            @Param("userId") Long userId,
            @Param("tenantId") Long tenantId,
            @Param("status") NotificationStatus status,
            @Param("types") Collection<NotificationType> types);

    @Query("SELECT n FROM Notification n WHERE n.userId = :userId " +
            "AND n.createdAt >= :windowStart AND n.createdAt <= :windowEnd " +
            "AND (n.expiresAt IS NULL OR n.expiresAt > :now) " +
            "AND (:tenantId IS NULL OR n.tenantId IS NULL OR n.tenantId = :tenantId) " +
            "ORDER BY n.createdAt ASC")
    List<Notification> findEligibleForDigest(
            @Param("userId") Long userId,
            @Param("tenantId") Long tenantId,
            @Param("windowStart") LocalDateTime windowStart,
            @Param("windowEnd") LocalDateTime windowEnd,
            @Param("now") LocalDateTime now);

    long countByCreatedAtBetween(LocalDateTime from, LocalDateTime to);

    long countByStatusAndCreatedAtBetween(NotificationStatus status, LocalDateTime from, LocalDateTime to);

    long countByLifecycleStatusAndCreatedAtBetween(NotificationLifecycleStatus lifecycleStatus, LocalDateTime from, LocalDateTime to);

    long countByChannelAndCreatedAtBetween(NotificationChannel channel, LocalDateTime from, LocalDateTime to);

    long countByTypeAndCreatedAtBetween(NotificationType type, LocalDateTime from, LocalDateTime to);

    @Query("SELECT MIN(n.createdAt) FROM Notification n WHERE n.lifecycleStatus IN :pendingStatuses")
    Optional<LocalDateTime> findOldestPendingCreatedAt(@Param("pendingStatuses") Collection<NotificationLifecycleStatus> pendingStatuses);
}
