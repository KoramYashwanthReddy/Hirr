package com.hyrrapp.modules.notification.repository;

import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByUserId(Long userId, Pageable pageable);

    java.util.List<Notification> findByUserId(Long userId);

    Page<Notification> findByUserIdAndStatus(Long userId, NotificationStatus status, Pageable pageable);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, NotificationStatus status);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    Optional<Notification> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdAndUserId(Long id, Long userId);

    void deleteByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("UPDATE Notification n SET n.status = 'READ', n.readAt = :now, n.updatedAt = :now WHERE n.user.id = :userId AND n.status = 'UNREAD'")
    int markAllAsReadByUserId(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    @Query("SELECT n FROM Notification n WHERE n.user.id = :userId AND (n.type IN :types OR n.relatedResourceType IN :resourceTypes)")
    Page<Notification> findReferralNotifications(
            @Param("userId") Long userId,
            @Param("types") java.util.Collection<NotificationType> types,
            @Param("resourceTypes") java.util.Collection<com.hyrrapp.modules.notification.entity.RelatedResourceType> resourceTypes,
            Pageable pageable);

    @Query("SELECT COUNT(n) FROM Notification n WHERE n.user.id = :userId AND n.status = 'UNREAD' AND (n.type IN :types OR n.relatedResourceType IN :resourceTypes)")
    long countUnreadReferralNotifications(
            @Param("userId") Long userId,
            @Param("types") java.util.Collection<NotificationType> types,
            @Param("resourceTypes") java.util.Collection<com.hyrrapp.modules.notification.entity.RelatedResourceType> resourceTypes);

    @Modifying
    @Query("UPDATE Notification n SET n.status = 'READ', n.readAt = :now, n.updatedAt = :now WHERE n.user.id = :userId AND n.status = 'UNREAD' AND (n.type IN :types OR n.relatedResourceType IN :resourceTypes)")
    int markAllReferralAsReadByUserId(
            @Param("userId") Long userId,
            @Param("types") java.util.Collection<NotificationType> types,
            @Param("resourceTypes") java.util.Collection<com.hyrrapp.modules.notification.entity.RelatedResourceType> resourceTypes,
            @Param("now") LocalDateTime now);
}
