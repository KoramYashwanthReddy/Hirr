package com.hyrrapp.modules.notification.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationPreferenceResponse;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.dto.UnreadNotificationCountResponse;
import com.hyrrapp.modules.notification.dto.UpdateNotificationPreferenceRequest;
import org.springframework.data.domain.Pageable;

public interface NotificationService {

    PageResponse<NotificationResponse> getNotifications(String userEmail, Pageable pageable);

    PageResponse<NotificationResponse> getUnreadNotifications(String userEmail, Pageable pageable);

    UnreadNotificationCountResponse getUnreadCount(String userEmail);

    NotificationResponse getNotificationById(Long id, String userEmail);

    NotificationResponse markAsRead(Long id, String userEmail);

    NotificationResponse markAsUnread(Long id, String userEmail);

    int markAllAsRead(String userEmail);

    void deleteNotification(Long id, String userEmail);

    NotificationResponse createNotification(CreateNotificationCommand command);

    NotificationPreferenceResponse getPreferences(String userEmail);

    NotificationPreferenceResponse updatePreferences(String userEmail, UpdateNotificationPreferenceRequest request);
}
