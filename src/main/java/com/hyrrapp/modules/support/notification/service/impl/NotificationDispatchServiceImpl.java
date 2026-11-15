package com.hyrrapp.modules.support.notification.service.impl;

import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.notification.dto.*;
import com.hyrrapp.modules.support.notification.entity.*;
import com.hyrrapp.modules.support.notification.repository.*;
import com.hyrrapp.modules.support.notification.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDispatchServiceImpl implements NotificationDispatchService {

    private final NotificationRecordRepository recordRepository;
    private final NotificationDeliveryRepository deliveryRepository;
    private final NotificationTemplateRepository templateRepository;
    private final NotificationPreferenceService preferenceService;
    private final TemplateRenderingEngine renderingEngine;

    @Autowired(required = false)
    private NotificationService canonicalNotificationService;

    @Override
    @Transactional
    public NotificationRecordDto dispatchNotification(DispatchNotificationRequest request) {
        if (request.getRecipientId() == null) {
            throw new IllegalArgumentException("recipientId is required");
        }
        if (request.getCategory() == null || request.getCategory().isBlank()) {
            throw new IllegalArgumentException("category is required");
        }

        String renderedTitle = request.getTitle();
        String renderedContent = request.getContent();
        String renderedSubject = null;
        String templateId = null;
        Integer templateVersion = null;

        Map<String, Object> vars = request.getTemplateVariables() != null ? request.getTemplateVariables() : Collections.emptyMap();

        if (request.getTemplateKey() != null && !request.getTemplateKey().isBlank()) {
            Optional<NotificationTemplateEntity> tmplOpt = templateRepository.findByTemplateKey(request.getTemplateKey());
            if (tmplOpt.isPresent()) {
                NotificationTemplateEntity tmpl = tmplOpt.get();
                templateId = tmpl.getTemplateId();
                templateVersion = tmpl.getVersion();
                renderedSubject = renderingEngine.render(tmpl.getSubjectTemplate(), vars);
                renderedTitle = renderingEngine.render(tmpl.getTitleTemplate(), vars);
                renderedContent = renderingEngine.render(tmpl.getBodyTemplate(), vars);
            }
        }

        if (renderedTitle == null || renderedTitle.isBlank()) {
            renderedTitle = "Support Notification";
        }
        if (renderedContent == null || renderedContent.isBlank()) {
            renderedContent = "You have a new support notification.";
        }

        // Evaluate recipient preferences & policies
        NotificationPreferenceEntity pref = preferenceService.getOrCreatePreference(request.getRecipientId(), request.getCategory());
        boolean isMandatory = preferenceService.isCategoryMandatory(request.getCategory());
        boolean isQuiet = preferenceService.isQuietHoursActive(pref, Instant.now());

        String recordId = "SNR-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        NotificationRecordEntity record = NotificationRecordEntity.builder()
                .recordId(recordId)
                .recipientId(request.getRecipientId())
                .recipientEmail(request.getRecipientEmail())
                .companyId(request.getCompanyId())
                .category(request.getCategory())
                .eventType(request.getEventType())
                .templateId(templateId)
                .templateVersion(templateVersion)
                .title(renderedTitle)
                .content(renderedContent)
                .renderedSubject(renderedSubject)
                .status("DISPATCHED")
                .correlationId(request.getCorrelationId())
                .createdAt(Instant.now())
                .build();

        NotificationRecordEntity savedRecord = recordRepository.save(record);

        List<NotificationDeliveryEntity> deliveries = new ArrayList<>();

        // 1. In-App Channel Evaluation
        NotificationDeliveryEntity inAppDelivery = evaluateInAppDelivery(savedRecord, pref, isMandatory, isQuiet);
        deliveries.add(deliveryRepository.save(inAppDelivery));

        // 2. Email Channel Evaluation
        NotificationDeliveryEntity emailDelivery = evaluateEmailDelivery(savedRecord, pref, isMandatory, isQuiet);
        deliveries.add(deliveryRepository.save(emailDelivery));

        // Forward to canonical notification service if in-app delivered
        if ("DELIVERED".equals(inAppDelivery.getStatus()) && canonicalNotificationService != null) {
            try {
                canonicalNotificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(savedRecord.getRecipientId())
                        .type(NotificationType.GENERAL)
                        .title(savedRecord.getTitle())
                        .message(savedRecord.getContent())
                        .idempotencyKey(savedRecord.getCorrelationId() != null ? savedRecord.getCorrelationId() : savedRecord.getRecordId())
                        .build());
            } catch (Exception e) {
                log.warn("Canonical NotificationService ingestion skipped: {}", e.getMessage());
            }
        }

        boolean allSuppressed = deliveries.stream().allMatch(d -> "SUPPRESSED".equals(d.getStatus()));
        if (allSuppressed) {
            savedRecord.setStatus("SUPPRESSED");
            savedRecord.setSuppressionReason("All delivery channels suppressed by user preferences or quiet hours");
            savedRecord = recordRepository.save(savedRecord);
        }

        return toRecordDto(savedRecord, deliveries);
    }

    private NotificationDeliveryEntity evaluateInAppDelivery(NotificationRecordEntity record,
                                                            NotificationPreferenceEntity pref,
                                                            boolean isMandatory,
                                                            boolean isQuiet) {
        String deliveryId = "SND-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        String destination = "USER:" + record.getRecipientId();

        if (isQuiet && !isMandatory) {
            return NotificationDeliveryEntity.builder()
                    .deliveryId(deliveryId)
                    .notificationRecordId(record.getRecordId())
                    .channel("IN_APP")
                    .destination(destination)
                    .status("SUPPRESSED")
                    .failureCategory("QUIET_HOURS_SUPPRESSED")
                    .failureSummary("Delivery suppressed due to recipient quiet hours")
                    .createdAt(Instant.now())
                    .build();
        }

        if (!isMandatory && Boolean.FALSE.equals(pref.getChannelInApp())) {
            return NotificationDeliveryEntity.builder()
                    .deliveryId(deliveryId)
                    .notificationRecordId(record.getRecordId())
                    .channel("IN_APP")
                    .destination(destination)
                    .status("SUPPRESSED")
                    .failureCategory("POLICY_SUPPRESSED")
                    .failureSummary("Delivery suppressed by user channel preference")
                    .createdAt(Instant.now())
                    .build();
        }

        return NotificationDeliveryEntity.builder()
                .deliveryId(deliveryId)
                .notificationRecordId(record.getRecordId())
                .channel("IN_APP")
                .destination(destination)
                .status("DELIVERED")
                .failureCategory("NONE")
                .deliveredAt(Instant.now())
                .createdAt(Instant.now())
                .build();
    }

    private NotificationDeliveryEntity evaluateEmailDelivery(NotificationRecordEntity record,
                                                            NotificationPreferenceEntity pref,
                                                            boolean isMandatory,
                                                            boolean isQuiet) {
        String deliveryId = "SND-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        String email = record.getRecipientEmail();

        if (email == null || email.isBlank()) {
            return NotificationDeliveryEntity.builder()
                    .deliveryId(deliveryId)
                    .notificationRecordId(record.getRecordId())
                    .channel("EMAIL")
                    .destination("UNCONFIGURED")
                    .status("FAILED")
                    .failureCategory("INVALID_RECIPIENT")
                    .failureSummary("Recipient email address not provided")
                    .createdAt(Instant.now())
                    .build();
        }

        if (isQuiet && !isMandatory) {
            return NotificationDeliveryEntity.builder()
                    .deliveryId(deliveryId)
                    .notificationRecordId(record.getRecordId())
                    .channel("EMAIL")
                    .destination(email)
                    .status("SUPPRESSED")
                    .failureCategory("QUIET_HOURS_SUPPRESSED")
                    .failureSummary("Delivery suppressed due to recipient quiet hours")
                    .createdAt(Instant.now())
                    .build();
        }

        if (!isMandatory && Boolean.FALSE.equals(pref.getChannelEmail())) {
            return NotificationDeliveryEntity.builder()
                    .deliveryId(deliveryId)
                    .notificationRecordId(record.getRecordId())
                    .channel("EMAIL")
                    .destination(email)
                    .status("SUPPRESSED")
                    .failureCategory("POLICY_SUPPRESSED")
                    .failureSummary("Delivery suppressed by user channel preference")
                    .createdAt(Instant.now())
                    .build();
        }

        return NotificationDeliveryEntity.builder()
                .deliveryId(deliveryId)
                .notificationRecordId(record.getRecordId())
                .channel("EMAIL")
                .destination(email)
                .status("DELIVERED")
                .failureCategory("NONE")
                .deliveredAt(Instant.now())
                .createdAt(Instant.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationRecordDto> getInbox(Long recipientId, Boolean unreadOnly, Pageable pageable) {
        Page<NotificationRecordEntity> page;
        if (Boolean.TRUE.equals(unreadOnly)) {
            page = recordRepository.findByRecipientIdAndIsReadOrderByCreatedAtDesc(recipientId, false, pageable);
        } else {
            page = recordRepository.findByRecipientIdOrderByCreatedAtDesc(recipientId, pageable);
        }

        return page.map(r -> toRecordDto(r, deliveryRepository.findByNotificationRecordId(r.getRecordId())));
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadCountDto getUnreadCount(Long recipientId) {
        long count = recordRepository.countByRecipientIdAndIsReadFalse(recipientId);
        return UnreadCountDto.builder()
                .recipientId(recipientId)
                .unreadCount(count)
                .build();
    }

    @Override
    @Transactional
    public NotificationRecordDto markAsRead(String recordId, Long recipientId) {
        NotificationRecordEntity record = recordRepository.findById(recordId)
                .orElseThrow(() -> new IllegalArgumentException("Notification record not found: " + recordId));

        if (!record.getRecipientId().equals(recipientId)) {
            throw new SecurityException("Recipient does not own this notification");
        }

        record.setIsRead(true);
        record.setReadAt(Instant.now());
        NotificationRecordEntity updated = recordRepository.save(record);

        return toRecordDto(updated, deliveryRepository.findByNotificationRecordId(recordId));
    }

    @Override
    @Transactional
    public int markAllAsRead(Long recipientId) {
        return recordRepository.markAllAsReadForUser(recipientId, Instant.now());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationDeliveryDto> getDeliveries(Pageable pageable) {
        return deliveryRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toDeliveryDto);
    }

    private NotificationRecordDto toRecordDto(NotificationRecordEntity entity, List<NotificationDeliveryEntity> deliveries) {
        return NotificationRecordDto.builder()
                .recordId(entity.getRecordId())
                .recipientId(entity.getRecipientId())
                .recipientEmail(entity.getRecipientEmail())
                .companyId(entity.getCompanyId())
                .category(entity.getCategory())
                .eventType(entity.getEventType())
                .templateId(entity.getTemplateId())
                .templateVersion(entity.getTemplateVersion())
                .title(entity.getTitle())
                .content(entity.getContent())
                .renderedSubject(entity.getRenderedSubject())
                .readAt(entity.getReadAt())
                .isRead(entity.getIsRead())
                .status(entity.getStatus())
                .suppressionReason(entity.getSuppressionReason())
                .correlationId(entity.getCorrelationId())
                .createdAt(entity.getCreatedAt())
                .deliveries(deliveries != null ? deliveries.stream().map(this::toDeliveryDto).collect(Collectors.toList()) : Collections.emptyList())
                .build();
    }

    private NotificationDeliveryDto toDeliveryDto(NotificationDeliveryEntity entity) {
        return NotificationDeliveryDto.builder()
                .deliveryId(entity.getDeliveryId())
                .notificationRecordId(entity.getNotificationRecordId())
                .channel(entity.getChannel())
                .destination(entity.getDestination())
                .status(entity.getStatus())
                .failureCategory(entity.getFailureCategory())
                .failureSummary(entity.getFailureSummary())
                .deliveredAt(entity.getDeliveredAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

