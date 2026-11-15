package com.hyrrapp.modules.support.notification.service;

import com.hyrrapp.modules.support.notification.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface NotificationDispatchService {
    NotificationRecordDto dispatchNotification(DispatchNotificationRequest request);
    Page<NotificationRecordDto> getInbox(Long recipientId, Boolean unreadOnly, Pageable pageable);
    UnreadCountDto getUnreadCount(Long recipientId);
    NotificationRecordDto markAsRead(String recordId, Long recipientId);
    int markAllAsRead(Long recipientId);
    Page<NotificationDeliveryDto> getDeliveries(Pageable pageable);
}

