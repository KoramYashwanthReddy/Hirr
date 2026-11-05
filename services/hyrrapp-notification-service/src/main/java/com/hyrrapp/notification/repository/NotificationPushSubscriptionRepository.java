package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationPushSubscription;
import com.hyrrapp.notification.entity.PushSubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationPushSubscriptionRepository extends JpaRepository<NotificationPushSubscription, Long> {

    Optional<NotificationPushSubscription> findByUserIdAndEndpoint(Long userId, String endpoint);

    List<NotificationPushSubscription> findByUserIdAndStatus(Long userId, PushSubscriptionStatus status);

    List<NotificationPushSubscription> findByUserIdAndTenantIdAndStatus(Long userId, Long tenantId, PushSubscriptionStatus status);

    @Query("SELECT s FROM NotificationPushSubscription s WHERE s.userId = :userId AND (:tenantId IS NULL OR s.tenantId = :tenantId) AND s.status = :status")
    List<NotificationPushSubscription> findActiveSubscriptions(
            @Param("userId") Long userId,
            @Param("tenantId") Long tenantId,
            @Param("status") PushSubscriptionStatus status
    );

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE NotificationPushSubscription s SET s.status = :newStatus, s.updatedAt = CURRENT_TIMESTAMP WHERE s.userId = :userId AND s.endpoint = :endpoint")
    int updateSubscriptionStatus(
            @Param("userId") Long userId,
            @Param("endpoint") String endpoint,
            @Param("newStatus") PushSubscriptionStatus newStatus
    );

    @Transactional
    void deleteByUserIdAndEndpoint(Long userId, String endpoint);

    long countByUserIdAndStatus(Long userId, PushSubscriptionStatus status);
}

