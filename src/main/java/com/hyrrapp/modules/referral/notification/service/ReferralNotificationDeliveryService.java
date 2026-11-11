package com.hyrrapp.modules.referral.notification.service;

import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationCatalogItemResponse;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationLogResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ReferralNotificationDeliveryService {

    /**
     * Ingests and processes a referral or credit lifecycle domain event,
     * dispatching in-app notifications and email communications effectively-once
     * according to user preferences and privacy restrictions.
     */
    void dispatchReferralDomainEventNotification(DomainEvent event);

    /**
     * Retrieves paginated referral-specific notifications for the authenticated user.
     */
    Page<NotificationResponse> getUserReferralNotifications(Long userId, Pageable pageable);

    /**
     * Gets unread referral notification count for the authenticated user.
     */
    long getUnreadReferralNotificationCount(Long userId);

    /**
     * Marks a specific referral notification as READ if owned by the user.
     */
    NotificationResponse markReferralNotificationAsRead(Long id, Long userId);

    /**
     * Marks all referral notifications for the user as READ.
     */
    int markAllReferralNotificationsAsRead(Long userId);

    /**
     * Administrative search over delivery logs with filtering.
     */
    Page<ReferralNotificationLogResponse> searchDeliveryLogs(
            String tenantId, String eventId, NotificationType notificationType, Pageable pageable);

    /**
     * Returns the full catalog of referral notifications.
     */
    List<ReferralNotificationCatalogItemResponse> getCatalogItems();
}

