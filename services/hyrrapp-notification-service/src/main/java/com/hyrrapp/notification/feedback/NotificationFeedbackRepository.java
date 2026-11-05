package com.hyrrapp.notification.feedback;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface NotificationFeedbackRepository extends JpaRepository<NotificationFeedback, Long> {

    java.util.List<NotificationFeedback> findByUserId(Long userId);

    Optional<NotificationFeedback> findByNotificationIdAndUserId(Long notificationId, Long userId);

    @Query("SELECT f FROM NotificationFeedback f WHERE f.notificationId = :notificationId " +
           "AND f.userId = :userId AND (:tenantId IS NULL OR f.tenantId = :tenantId)")
    Optional<NotificationFeedback> findByNotificationIdAndUserAndTenant(
            @Param("notificationId") Long notificationId,
            @Param("userId") Long userId,
            @Param("tenantId") Long tenantId);

    @Query("SELECT f FROM NotificationFeedback f WHERE " +
           "(:tenantId IS NULL OR f.tenantId = :tenantId) AND " +
           "(:feedbackType IS NULL OR f.feedbackType = :feedbackType)")
    Page<NotificationFeedback> findTenantSafeFiltered(
            @Param("tenantId") Long tenantId,
            @Param("feedbackType") FeedbackType feedbackType,
            Pageable pageable);

    @Query("SELECT COUNT(f) FROM NotificationFeedback f WHERE " +
           "(:tenantId IS NULL OR f.tenantId = :tenantId) AND " +
           "f.createdAt >= :since")
    long countSince(@Param("tenantId") Long tenantId, @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(f) FROM NotificationFeedback f WHERE " +
           "(:tenantId IS NULL OR f.tenantId = :tenantId) AND " +
           "f.feedbackType = :type AND " +
           "f.createdAt >= :since")
    long countByTypeSince(
            @Param("tenantId") Long tenantId,
            @Param("type") FeedbackType type,
            @Param("since") LocalDateTime since);
}

