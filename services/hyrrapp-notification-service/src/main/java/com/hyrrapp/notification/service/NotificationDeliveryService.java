package com.hyrrapp.notification.service;

import com.hyrrapp.notification.dto.NotificationDispatchRequest;
import com.hyrrapp.notification.dto.WebhookDispatchRequest;
import com.hyrrapp.notification.entity.NotificationEvent;
import com.hyrrapp.notification.entity.WebhookDeliveryRecord;
import com.hyrrapp.notification.repository.NotificationEventRepository;
import com.hyrrapp.notification.repository.WebhookDeliveryRecordRepository;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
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
    public List<NotificationEvent> getNotificationsByEmail(String email, NotificationPrincipal principal, Pageable pageable) {
        requireRecipient(principal);
        if (email == null || !principal.getEmail().equalsIgnoreCase(email.trim())) {
            throw new AccessDeniedException("Notification recipient does not match authenticated user");
        }
        if (pageable == null || !pageable.isPaged() || pageable.getPageSize() > 50) {
            throw new IllegalArgumentException("A bounded notification page is required");
        }
        return notificationRepository.findVisibleByRecipient(principal.getEmail(), principal.getId(),
                principal.getCompanyId(), pageable);
    }

    @Transactional
    public boolean markAsRead(Long id, NotificationPrincipal principal) {
        requireRecipient(principal);
        if (id == null || id <= 0) {
            throw new ResourceNotFoundException("NotificationEvent", "id", id);
        }
        var visible = notificationRepository.findVisibleById(id, principal.getEmail(), principal.getId(),
                principal.getCompanyId());
        if (visible.isEmpty() && notificationRepository.existsById(id)) {
            throw new ResourceNotFoundException("NotificationEvent", "id", id);
        }
        return visible.map(notif -> {
            notif.setStatus(NotificationEvent.Status.READ);
            notificationRepository.save(notif);
            return true;
        }).orElse(false);
    }

    private void requireRecipient(NotificationPrincipal principal) {
        if (principal == null || !principal.isEnabled() || principal.getId() == null
                || principal.getId() <= 0 || principal.getEmail() == null || principal.getEmail().isBlank()) {
            throw new AccessDeniedException("Authenticated notification recipient is required");
        }
    }
}
