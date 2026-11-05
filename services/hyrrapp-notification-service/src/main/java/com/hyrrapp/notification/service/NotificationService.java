package com.hyrrapp.notification.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.notification.dto.*;
import org.springframework.data.domain.Pageable;

public interface NotificationService {

    PageResponse<NotificationResponse> getNotifications(Long userId, Pageable pageable);

    PageResponse<NotificationResponse> getNotifications(Long userId, com.hyrrapp.notification.entity.NotificationStatus status, String category, com.hyrrapp.notification.entity.NotificationType type, Pageable pageable);

    PageResponse<NotificationResponse> getUnreadNotifications(Long userId, Pageable pageable);

    UnreadNotificationCountResponse getUnreadCount(Long userId);

    NotificationResponse getNotificationById(Long id, Long userId);

    NotificationResponse markAsRead(Long id, Long userId);

    NotificationResponse markAsUnread(Long id, Long userId);

    int markAllAsRead(Long userId);

    void deleteNotification(Long id, Long userId);

    NotificationResponse createNotification(CreateNotificationCommand command);

    NotificationPreferenceResponse getPreferences(Long userId);

    NotificationPreferenceResponse updatePreferences(Long userId, UpdateNotificationPreferenceRequest request);
}
