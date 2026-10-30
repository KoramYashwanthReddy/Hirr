package com.hyrrapp.modules.recruitment.notification.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.service.BackgroundJobSchedulerService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.governance.enums.AuditActorType;
import com.hyrrapp.modules.recruitment.governance.enums.AuditDataClassification;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import com.hyrrapp.modules.recruitment.notification.dto.RecruitmentNotificationDeliveryDto;
import com.hyrrapp.modules.recruitment.notification.dto.RecruitmentNotificationRequestDto;
import com.hyrrapp.modules.recruitment.notification.entity.RecruitmentNotificationDelivery;
import com.hyrrapp.modules.recruitment.notification.repository.RecruitmentNotificationDeliveryRepository;
import com.hyrrapp.modules.recruitment.notification.service.RecruitmentNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecruitmentNotificationServiceImpl implements RecruitmentNotificationService {

    private final RecruitmentNotificationDeliveryRepository deliveryRepository;
    private final NotificationService notificationService;
    private final NotificationPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final EmailCommunicationService emailCommunicationService;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private BackgroundJobSchedulerService backgroundJobSchedulerService;

    @Autowired(required = false)
    private RecruitmentAuditLogService auditLogService;

    @Override
    @Transactional
    public RecruitmentNotificationDeliveryDto dispatchNotification(RecruitmentNotificationRequestDto request) {
        if (request == null) {
            throw new IllegalArgumentException("Notification request cannot be null");
        }

        Long recipientUserId = request.getRecipientUserId();
        String recipientEmail = request.getRecipientEmail();

        if (recipientUserId == null && recipientEmail != null) {
            Optional<User> uOpt = userRepository.findByEmail(recipientEmail);
            if (uOpt.isPresent()) {
                recipientUserId = uOpt.get().getId();
            }
        }
        if (recipientEmail == null && recipientUserId != null) {
            Optional<User> uOpt = userRepository.findById(recipientUserId);
            if (uOpt.isPresent()) {
                recipientEmail = uOpt.get().getEmail();
            }
        }

        if (recipientUserId == null && recipientEmail == null) {
            throw new IllegalArgumentException("Either recipientUserId or recipientEmail must be provided");
        }

        String channel = request.getChannel() != null ? request.getChannel().toUpperCase() : "BOTH";
        String notificationType = request.getNotificationType() != null ? request.getNotificationType() : "GENERAL";
        Long tenantId = request.getTenantId() != null ? request.getTenantId() : 0L;

        // 1. Idempotency Check
        String idempotencyKey = request.getIdempotencyKey();
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<RecruitmentNotificationDelivery> existing = deliveryRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Idempotent hit for notification delivery key={}: returning existing deliveryRef={}",
                        idempotencyKey, existing.get().getDeliveryRef());
                return toDto(existing.get());
            }
        }

        String deliveryRef = "DELIV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        // 2. Preference and Channel Eligibility Evaluation
        boolean inAppEligible = isNotificationEligible(recipientUserId, notificationType, "IN_APP", request.isMandatory());
        boolean emailEligible = isNotificationEligible(recipientUserId, notificationType, "EMAIL", request.isMandatory());

        Long inAppNotificationId = null;
        String deliveryStatus = "PENDING";
        String providerMessageId = null;
        String failureReason = null;
        String errorCategory = null;

        // 3. Dispatch In-App Notification if eligible
        if (inAppEligible && recipientUserId != null && ("BOTH".equals(channel) || "IN_APP".equals(channel))) {
            try {
                NotificationType notifType = mapToNotificationType(notificationType);
                RelatedResourceType resType = mapToResourceType(request.getRelatedResourceType());

                CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                        .userId(recipientUserId)
                        .type(notifType)
                        .title(request.getTitle())
                        .message(request.getMessage())
                        .relatedResourceType(resType)
                        .relatedResourceId(request.getRelatedResourceId())
                        .idempotencyKey(idempotencyKey != null ? "inapp-" + idempotencyKey : null)
                        .build();

                NotificationResponse response = notificationService.createNotification(cmd);
                if (response != null) {
                    inAppNotificationId = response.getId();
                    deliveryStatus = "DISPATCHED";
                }
            } catch (Exception ex) {
                log.warn("Failed to create in-app notification for user {}: {}", recipientUserId, ex.getMessage());
            }
        }

        // 4. Dispatch Email Notification if eligible
        if (emailEligible && recipientEmail != null && ("BOTH".equals(channel) || "EMAIL".equals(channel))) {
            try {
                SendEmailRequest emailReq = SendEmailRequest.builder()
                        .userId(recipientUserId)
                        .recipientEmail(recipientEmail)
                        .recipientName(recipientEmail)
                        .subject(request.getTitle())
                        .emailType(EmailType.GENERAL)
                        .templateVariables(request.getMetadata() != null ? request.getMetadata() : Collections.emptyMap())
                        .relatedResourceType(request.getRelatedResourceType())
                        .relatedResourceId(request.getRelatedResourceId())
                        .idempotencyKey(idempotencyKey != null ? "email-" + idempotencyKey : null)
                        .build();

                EmailResponse emailResp = emailCommunicationService.sendEmail(emailReq);
                if (emailResp != null) {
                    deliveryStatus = "DELIVERED";
                    providerMessageId = "msg-" + emailResp.getId();
                }
            } catch (Exception ex) {
                log.warn("Direct email delivery failed for {}: {}", recipientEmail, ex.getMessage());
                deliveryStatus = "RETRY_SCHEDULED";
                errorCategory = "TRANSIENT_NETWORK";
                failureReason = ex.getMessage();

                // Asynchronously queue durable background job for retry if scheduler service available
                if (backgroundJobSchedulerService != null) {
                    try {
                        backgroundJobSchedulerService.scheduleOneTimeJob(
                                JobType.RECRUITMENT_NOTIFICATION_DISPATCH,
                                "Retry-Notification-" + deliveryRef,
                                LocalDateTime.now().plusSeconds(30),
                                4,
                                String.valueOf(tenantId),
                                request.getRelatedResourceType(),
                                request.getRelatedResourceId(),
                                request.getCorrelationId(),
                                "job-" + deliveryRef,
                                Map.of("deliveryRef", deliveryRef, "recipientEmail", recipientEmail, "title", request.getTitle())
                        );
                    } catch (Exception jobEx) {
                        log.warn("Failed to schedule background job for notification {}: {}", deliveryRef, jobEx.getMessage());
                    }
                }
            }
        }

        String payloadJson = "{}";
        if (request.getMetadata() != null && !request.getMetadata().isEmpty()) {
            try {
                payloadJson = objectMapper.writeValueAsString(request.getMetadata());
            } catch (Exception ignored) {}
        }

        RecruitmentNotificationDelivery delivery = RecruitmentNotificationDelivery.builder()
                .deliveryRef(deliveryRef)
                .notificationId(inAppNotificationId)
                .recipientUserId(recipientUserId != null ? recipientUserId : 0L)
                .recipientEmail(recipientEmail != null ? recipientEmail : "unknown@hyrrapp.internal")
                .tenantId(tenantId)
                .notificationType(notificationType)
                .channel(channel)
                .status(deliveryStatus)
                .attemptCount(1)
                .maxAttempts(5)
                .nextRetryAt("RETRY_SCHEDULED".equals(deliveryStatus) ? LocalDateTime.now().plusSeconds(30) : null)
                .providerMessageId(providerMessageId)
                .errorCategory(errorCategory)
                .failureReason(failureReason)
                .idempotencyKey(idempotencyKey)
                .correlationId(request.getCorrelationId())
                .isMandatory(request.isMandatory())
                .payload(payloadJson)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .deliveredAt("DELIVERED".equals(deliveryStatus) ? LocalDateTime.now() : null)
                .build();

        RecruitmentNotificationDelivery saved = deliveryRepository.save(delivery);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isNotificationEligible(Long userId, String notificationType, String channel, boolean isMandatory) {
        if (isMandatory) {
            return true; // Operationally mandatory notifications always bypass preferences
        }
        if (userId == null) {
            return true;
        }

        Optional<NotificationPreference> prefOpt = preferenceRepository.findByUserId(userId);
        if (prefOpt.isEmpty()) {
            return true; // Default enabled
        }

        NotificationPreference pref = prefOpt.get();
        if (!pref.isEnabled()) {
            return false;
        }

        if ("IN_APP".equalsIgnoreCase(channel) && !pref.isInAppNotificationsEnabled()) {
            return false;
        }
        if ("EMAIL".equalsIgnoreCase(channel) && !pref.isEmailNotificationsEnabled()) {
            return false;
        }

        return true;
    }

    @Override
    @Transactional
    public RecruitmentNotificationDeliveryDto retryDelivery(String deliveryRef) {
        RecruitmentNotificationDelivery delivery = deliveryRepository.findByDeliveryRef(deliveryRef)
                .orElseThrow(() -> new IllegalArgumentException("Notification delivery not found: " + deliveryRef));

        delivery.setAttemptCount(delivery.getAttemptCount() + 1);
        delivery.setStatus("DISPATCHED");
        delivery.setNextRetryAt(null);
        delivery.setFailureReason(null);
        delivery.setErrorCategory(null);
        delivery.setUpdatedAt(LocalDateTime.now());

        try {
            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .userId(delivery.getRecipientUserId())
                    .recipientEmail(delivery.getRecipientEmail())
                    .recipientName(delivery.getRecipientEmail())
                    .subject("Recruitment Notification Retry: " + delivery.getNotificationType())
                    .emailType(EmailType.GENERAL)
                    .relatedResourceType(delivery.getNotificationType())
                    .relatedResourceId(delivery.getNotificationId())
                    .idempotencyKey("retry-" + deliveryRef + "-" + delivery.getAttemptCount())
                    .build();

            EmailResponse emailResp = emailCommunicationService.sendEmail(emailReq);
            if (emailResp != null) {
                delivery.setStatus("DELIVERED");
                delivery.setDeliveredAt(LocalDateTime.now());
                delivery.setProviderMessageId("retry-msg-" + emailResp.getId());
            }
        } catch (Exception ex) {
            log.warn("Manual retry failed for delivery {}: {}", deliveryRef, ex.getMessage());
            if (delivery.getAttemptCount() >= delivery.getMaxAttempts()) {
                delivery.setStatus("FAILED");
                delivery.setErrorCategory("PERMANENT_RETRY_EXHAUSTED");
            } else {
                delivery.setStatus("RETRY_SCHEDULED");
                delivery.setErrorCategory("TRANSIENT_NETWORK");
                delivery.setNextRetryAt(LocalDateTime.now().plusSeconds(60L * delivery.getAttemptCount()));
            }
            delivery.setFailureReason(ex.getMessage());
        }

        RecruitmentNotificationDelivery saved = deliveryRepository.save(delivery);

        if (auditLogService != null) {
            auditLogService.logEvent(
                    delivery.getTenantId(),
                    "NOTIFICATION_DELIVERY_RETRIED",
                    AuditActorType.ADMIN,
                    null,
                    "operator@hyrrapp.internal",
                    "NOTIFICATION_DELIVERY",
                    saved.getId(),
                    "RETRY",
                    saved.getStatus(),
                    AuditDataClassification.INTERNAL,
                    "Manual retry triggered for notification delivery: " + deliveryRef,
                    Map.of("attemptCount", saved.getAttemptCount(), "status", saved.getStatus()),
                    deliveryRef
            );
        }

        return toDto(saved);
    }

    @Override
    @Transactional
    public RecruitmentNotificationDeliveryDto cancelDelivery(String deliveryRef) {
        RecruitmentNotificationDelivery delivery = deliveryRepository.findByDeliveryRef(deliveryRef)
                .orElseThrow(() -> new IllegalArgumentException("Notification delivery not found: " + deliveryRef));

        delivery.setStatus("CANCELLED");
        delivery.setNextRetryAt(null);
        delivery.setUpdatedAt(LocalDateTime.now());
        RecruitmentNotificationDelivery saved = deliveryRepository.save(delivery);

        if (auditLogService != null) {
            auditLogService.logEvent(
                    delivery.getTenantId(),
                    "NOTIFICATION_DELIVERY_CANCELLED",
                    AuditActorType.ADMIN,
                    null,
                    "operator@hyrrapp.internal",
                    "NOTIFICATION_DELIVERY",
                    saved.getId(),
                    "CANCEL",
                    "SUCCESS",
                    AuditDataClassification.INTERNAL,
                    "Notification delivery cancelled: " + deliveryRef,
                    Map.of("deliveryRef", deliveryRef),
                    deliveryRef
            );
        }

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecruitmentNotificationDeliveryDto> getDeliveries(Long tenantId, String status, Pageable pageable) {
        if (status != null && !status.isBlank()) {
            return deliveryRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(tenantId, status, pageable)
                    .map(this::toDto);
        }
        return deliveryRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruitmentNotificationDeliveryDto> getCandidateDeliveries(Long candidateId) {
        return deliveryRepository.findByRecipientUserIdOrderByCreatedAtDesc(candidateId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    private NotificationType mapToNotificationType(String typeStr) {
        if (typeStr == null) return NotificationType.GENERAL;
        try {
            return NotificationType.valueOf(typeStr);
        } catch (IllegalArgumentException e) {
            return NotificationType.GENERAL;
        }
    }

    private RelatedResourceType mapToResourceType(String typeStr) {
        if (typeStr == null) return RelatedResourceType.GENERAL;
        String upper = typeStr.toUpperCase();
        if (upper.contains("APPLICATION")) return RelatedResourceType.APPLICATION;
        if (upper.contains("INTERVIEW")) return RelatedResourceType.INTERVIEW;
        if (upper.contains("OFFER")) return RelatedResourceType.GENERAL;
        if (upper.contains("VERIFICATION")) return RelatedResourceType.VERIFICATION_CASE;
        return RelatedResourceType.GENERAL;
    }

    private RecruitmentNotificationDeliveryDto toDto(RecruitmentNotificationDelivery entity) {
        return RecruitmentNotificationDeliveryDto.builder()
                .id(entity.getId())
                .deliveryRef(entity.getDeliveryRef())
                .notificationId(entity.getNotificationId())
                .recipientUserId(entity.getRecipientUserId())
                .recipientEmail(entity.getRecipientEmail())
                .tenantId(entity.getTenantId())
                .notificationType(entity.getNotificationType())
                .channel(entity.getChannel())
                .status(entity.getStatus())
                .attemptCount(entity.getAttemptCount())
                .maxAttempts(entity.getMaxAttempts())
                .nextRetryAt(entity.getNextRetryAt())
                .providerMessageId(entity.getProviderMessageId())
                .errorCategory(entity.getErrorCategory())
                .failureReason(entity.getFailureReason())
                .idempotencyKey(entity.getIdempotencyKey())
                .correlationId(entity.getCorrelationId())
                .isMandatory(entity.getIsMandatory())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .deliveredAt(entity.getDeliveredAt())
                .build();
    }
}

