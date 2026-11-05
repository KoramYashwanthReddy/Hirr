package com.hyrrapp.notification.service;

import com.hyrrapp.notification.dto.NotificationDispatchRequest;
import com.hyrrapp.notification.dto.WebhookDispatchRequest;
import com.hyrrapp.notification.entity.NotificationEvent;
import com.hyrrapp.notification.entity.WebhookDeliveryRecord;
import com.hyrrapp.notification.repository.NotificationEventRepository;
import com.hyrrapp.notification.repository.WebhookDeliveryRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDeliveryService {

    private final NotificationEventRepository notificationRepository;
    private final WebhookDeliveryRecordRepository webhookRepository;

    @Transactional
    public NotificationEvent dispatchNotification(NotificationDispatchRequest request) {
        Long boundTenantId = com.hyrrapp.common.communication.InternalTenantContext.getCompanyId();
        if (boundTenantId != null && request.getTenantId() != null && !boundTenantId.equals(request.getTenantId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Cross-tenant notification dispatch is forbidden");
        }
        Long effectiveTenantId = request.getTenantId() != null ? request.getTenantId() : boundTenantId;
        log.info("Dispatching notification to user ID {} with title '{}'", request.getUserId(), request.getTitle());

        NotificationEvent event = NotificationEvent.builder()
                .recipientEmail(request.getRecipientEmail())
                .userId(request.getUserId())
                .tenantId(effectiveTenantId)
                .title(request.getTitle())
                .message(request.getMessage())
                .channel(request.getChannel() != null ? request.getChannel() : NotificationEvent.Channel.IN_APP)
                .status(NotificationEvent.Status.DELIVERED)
                .deliveredAt(LocalDateTime.now())
                .build();

        return notificationRepository.save(event);
    }

    @Transactional
    public WebhookDeliveryRecord dispatchWebhook(WebhookDispatchRequest request) {
        Long boundTenantId = com.hyrrapp.common.communication.InternalTenantContext.getCompanyId();
        if (boundTenantId != null && request.getTenantId() != null && !boundTenantId.equals(request.getTenantId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Cross-tenant webhook dispatch is forbidden");
        }
        Long effectiveTenantId = request.getTenantId() != null ? request.getTenantId() : boundTenantId;
        log.info("Queueing webhook delivery to '{}' for event '{}'", request.getDestinationUrl(), request.getEventType());

        WebhookDeliveryRecord record = WebhookDeliveryRecord.builder()
                .tenantId(effectiveTenantId)
                .destinationUrl(request.getDestinationUrl())
                .eventType(request.getEventType())
                .payload(request.getPayload())
                .status(WebhookDeliveryRecord.Status.SUCCESS)
                .attempts(1)
                .lastAttemptAt(LocalDateTime.now())
                .build();

        return webhookRepository.save(record);
    }

    @Transactional(readOnly = true)
    public List<NotificationEvent> getNotificationsByEmail(String email) {
        return notificationRepository.findByRecipientEmailOrderByCreatedAtDesc(email);
    }

    @Transactional
    public boolean markAsRead(Long id) {
        return notificationRepository.findById(id).map(notif -> {
            notif.setStatus(NotificationEvent.Status.READ);
            notificationRepository.save(notif);
            return true;
        }).orElse(false);
    }
}
