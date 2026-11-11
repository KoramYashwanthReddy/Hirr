package com.hyrrapp.modules.referral.notification.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.mapper.NotificationMapper;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.referral.notification.catalog.ReferralNotificationCatalog;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationCatalogItemResponse;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationLogResponse;
import com.hyrrapp.modules.referral.notification.entity.ReferralNotificationLogEntity;
import com.hyrrapp.modules.referral.notification.repository.ReferralNotificationLogRepository;
import com.hyrrapp.modules.referral.notification.service.ReferralNotificationDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralNotificationDeliveryServiceImpl implements ReferralNotificationDeliveryService {

    private final ReferralNotificationLogRepository logRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final NotificationService notificationService;
    private final EmailCommunicationService emailCommunicationService;
    private final UserRepository userRepository;

    private static final Set<NotificationType> REFERRAL_NOTIFICATION_TYPES = Set.of(
            NotificationType.REFERRAL_SUBMITTED,
            NotificationType.REFERRAL_QUALIFIED,
            NotificationType.REFERRAL_COMPLETED,
            NotificationType.REFERRAL_CREDIT_AWARD_ISSUED,
            NotificationType.REFERRAL_CREDIT_AWARD_MATURED,
            NotificationType.REFERRAL_CREDIT_AWARD_EXPIRED,
            NotificationType.REFERRAL_CREDIT_CONSUMED,
            NotificationType.REFERRAL_CREDIT_REFUNDED,
            NotificationType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED,
            NotificationType.REFERRAL_CREDIT_REDEMPTION_FAILED,
            NotificationType.REFERRAL_DISPUTE_ADJUSTED
    );

    private static final Set<RelatedResourceType> REFERRAL_RESOURCE_TYPES = Set.of(
            RelatedResourceType.REFERRAL,
            RelatedResourceType.CREDIT_AWARD,
            RelatedResourceType.CREDIT_TRANSACTION,
            RelatedResourceType.REFERRAL_DISPUTE
    );

    @Override
    @Transactional
    public void dispatchReferralDomainEventNotification(DomainEvent event) {
        if (event == null || event.getEventType() == null) {
            return;
        }

        NotificationType notificationType = mapEventType(event.getEventType());
        if (notificationType == null) {
            return;
        }

        ReferralNotificationCatalog catalogItem = ReferralNotificationCatalog.findByNotificationType(notificationType)
                .orElse(null);
        if (catalogItem == null) {
            return;
        }

        Map<String, Object> payload = event.getPayload() != null ? event.getPayload() : Map.of();
        Long recipientUserId = resolveRecipientUserId(event, payload);
        if (recipientUserId == null) {
            log.warn("Cannot dispatch referral notification for event {}: no recipient resolved", event.getEventId());
            return;
        }

        String idempotencyKey = "ref-notif-log-" + event.getEventId() + "-" + recipientUserId;
        if (logRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
            log.info("Duplicate referral notification dispatch suppressed; idempotencyKey={}", idempotencyKey);
            return;
        }

        User recipientUser = userRepository.findById(recipientUserId).orElse(null);
        if (recipientUser == null) {
            log.warn("Recipient user ID {} not found for referral notification event {}", recipientUserId, event.getEventId());
            return;
        }

        NotificationPreference preference = preferenceRepository.findByUserId(recipientUserId)
                .orElse(null);

        boolean enabled = preference == null || preference.isEnabled();
        boolean categoryEnabled = isCategoryPermitted(preference, catalogItem.getCategory());
        boolean inAppEnabled = preference == null || preference.isInAppNotificationsEnabled();
        boolean emailEnabled = preference == null || preference.isEmailNotificationsEnabled();

        String title = catalogItem.getDefaultTitle();
        String message = buildPrivacySafeMessage(notificationType, payload);
        RelatedResourceType resourceType = mapResourceType(notificationType);
        String tenantId = event.getTenantId() != null && !event.getTenantId().isBlank() ? event.getTenantId() : "default";

        Long inAppNotificationId = null;
        boolean inAppDelivered = false;
        Long emailMessageId = null;
        String emailStatus = "NOT_REQUESTED";

        if (!enabled || !categoryEnabled) {
            emailStatus = "SUPPRESSED";
            log.debug("Referral notification suppressed by user preference for user ID {}, type {}", recipientUserId, notificationType);
        } else {
            // 1. In-app notification delivery
            if (inAppEnabled) {
                try {
                    String notifIdempotency = "notif-ref-" + event.getEventId() + "-" + recipientUserId;
                    CreateNotificationCommand command = CreateNotificationCommand.builder()
                            .userId(recipientUserId)
                            .type(notificationType)
                            .title(title)
                            .message(message)
                            .relatedResourceType(resourceType)
                            .relatedResourceId(event.getAggregateId())
                            .idempotencyKey(notifIdempotency)
                            .build();

                    NotificationResponse notifResponse = notificationService.createNotification(command);
                    if (notifResponse != null) {
                        inAppNotificationId = notifResponse.getId();
                        inAppDelivered = true;
                    }
                } catch (Exception ex) {
                    log.error("Failed to deliver in-app notification for event {}: {}", event.getEventId(), ex.getMessage());
                }
            } else {
                log.debug("In-app notification suppressed for user ID {}", recipientUserId);
            }

            // 2. Email delivery
            if (emailEnabled && catalogItem.isEmailPermitted() && recipientUser.getEmail() != null && !recipientUser.getEmail().isBlank()) {
                try {
                    String emailIdempotency = "email-ref-" + event.getEventId() + "-" + recipientUserId;
                    Map<String, Object> templateVars = new HashMap<>();
                    templateVars.put("userName", recipientUser.getName() != null ? recipientUser.getName() : recipientUser.getEmail());
                    templateVars.put("title", title);
                    templateVars.put("message", message);
                    templateVars.put("noticeTitle", title);
                    templateVars.put("noticeRef", "REF-" + event.getEventId());

                    SendEmailRequest emailRequest = SendEmailRequest.builder()
                            .userId(recipientUserId)
                            .recipientEmail(recipientUser.getEmail())
                            .recipientName(recipientUser.getName())
                            .emailType(catalogItem.getEmailType())
                            .subject(title)
                            .templateVariables(templateVars)
                            .relatedResourceType(resourceType.name())
                            .relatedResourceId(event.getAggregateId())
                            .idempotencyKey(emailIdempotency)
                            .build();

                    EmailResponse emailResp = emailCommunicationService.sendEmail(emailRequest);
                    if (emailResp != null) {
                        emailMessageId = emailResp.getId();
                        emailStatus = emailResp.getStatus() != null ? emailResp.getStatus().name() : "QUEUED";
                    } else {
                        emailStatus = "SUPPRESSED";
                    }
                } catch (Exception ex) {
                    log.error("Failed to deliver email notification for event {}: {}", event.getEventId(), ex.getMessage());
                    emailStatus = "FAILED";
                }
            } else {
                emailStatus = "SUPPRESSED";
            }
        }

        // 3. Persist distinct delivery log
        ReferralNotificationLogEntity logEntry = ReferralNotificationLogEntity.builder()
                .eventId(event.getEventId())
                .notificationType(notificationType)
                .recipientUserId(recipientUserId)
                .recipientEmail(recipientUser.getEmail())
                .tenantId(tenantId)
                .inAppNotificationId(inAppNotificationId)
                .inAppDelivered(inAppDelivered)
                .emailMessageId(emailMessageId)
                .emailStatus(emailStatus)
                .attemptCount(1)
                .idempotencyKey(idempotencyKey)
                .build();

        logRepository.save(logEntry);
        log.info("Referral notification log recorded for event {}, inAppDelivered={}, emailStatus={}",
                event.getEventId(), inAppDelivered, emailStatus);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationResponse> getUserReferralNotifications(Long userId, Pageable pageable) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }
        Page<Notification> page = notificationRepository.findReferralNotifications(
                userId, REFERRAL_NOTIFICATION_TYPES, REFERRAL_RESOURCE_TYPES, pageable);
        return page.map(NotificationMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public long getUnreadReferralNotificationCount(Long userId) {
        if (userId == null) {
            return 0L;
        }
        return notificationRepository.countUnreadReferralNotifications(
                userId, REFERRAL_NOTIFICATION_TYPES, REFERRAL_RESOURCE_TYPES);
    }

    @Override
    @Transactional
    public NotificationResponse markReferralNotificationAsRead(Long id, Long userId) {
        if (id == null || userId == null) {
            throw new IllegalArgumentException("Notification ID and User ID must not be null");
        }
        Notification notification = notificationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        notification.setStatus(NotificationStatus.READ);
        notification.setReadAt(LocalDateTime.now());
        notification.setUpdatedAt(LocalDateTime.now());
        Notification saved = notificationRepository.save(notification);
        return NotificationMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public int markAllReferralNotificationsAsRead(Long userId) {
        if (userId == null) {
            return 0;
        }
        return notificationRepository.markAllReferralAsReadByUserId(
                userId, REFERRAL_NOTIFICATION_TYPES, REFERRAL_RESOURCE_TYPES, LocalDateTime.now());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralNotificationLogResponse> searchDeliveryLogs(
            String tenantId, String eventId, NotificationType notificationType, Pageable pageable) {
        String cleanTenant = tenantId != null && !tenantId.isBlank() ? tenantId.trim() : null;
        String cleanEvent = eventId != null && !eventId.isBlank() ? eventId.trim() : null;

        Page<ReferralNotificationLogEntity> logs = logRepository.searchLogs(
                cleanTenant, cleanEvent, notificationType, pageable);
        return logs.map(this::toLogResponse);
    }

    @Override
    public List<ReferralNotificationCatalogItemResponse> getCatalogItems() {
        return ReferralNotificationCatalog.getAllEntries().stream()
                .map(item -> ReferralNotificationCatalogItemResponse.builder()
                        .name(item.name())
                        .notificationType(item.getNotificationType())
                        .emailType(item.getEmailType())
                        .category(item.getCategory())
                        .privacyTier(item.getPrivacyTier())
                        .emailPermitted(item.isEmailPermitted())
                        .defaultTitle(item.getDefaultTitle())
                        .description(item.getDescription())
                        .build())
                .toList();
    }

    private NotificationType mapEventType(EventType eventType) {
        return switch (eventType) {
            case REFERRAL_SUBMITTED -> NotificationType.REFERRAL_SUBMITTED;
            case REFERRAL_QUALIFIED -> NotificationType.REFERRAL_QUALIFIED;
            case REFERRAL_COMPLETED -> NotificationType.REFERRAL_COMPLETED;
            case REFERRAL_CREDIT_AWARD_ISSUED -> NotificationType.REFERRAL_CREDIT_AWARD_ISSUED;
            case REFERRAL_CREDIT_AWARD_MATURED -> NotificationType.REFERRAL_CREDIT_AWARD_MATURED;
            case REFERRAL_CREDIT_AWARD_EXPIRED -> NotificationType.REFERRAL_CREDIT_AWARD_EXPIRED;
            case REFERRAL_CREDIT_CONSUMED -> NotificationType.REFERRAL_CREDIT_CONSUMED;
            case REFERRAL_CREDIT_REFUNDED -> NotificationType.REFERRAL_CREDIT_REFUNDED;
            case REFERRAL_CREDIT_REDEMPTION_SUCCEEDED -> NotificationType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED;
            case REFERRAL_CREDIT_REDEMPTION_FAILED -> NotificationType.REFERRAL_CREDIT_REDEMPTION_FAILED;
            case REFERRAL_DISPUTE_ADJUSTED -> NotificationType.REFERRAL_DISPUTE_ADJUSTED;
            default -> null;
        };
    }

    private Long resolveRecipientUserId(DomainEvent event, Map<String, Object> payload) {
        // Priority 1: explicitly designated referrerUserId or recipientUserId in payload
        if (payload.get("referrerUserId") instanceof Number num) {
            return num.longValue();
        }
        if (payload.get("recipientUserId") instanceof Number num) {
            return num.longValue();
        }
        if (payload.get("walletOwnerUserId") instanceof Number num) {
            return num.longValue();
        }
        if (payload.get("userId") instanceof Number num) {
            return num.longValue();
        }
        // Priority 2: event-level user ID
        return event.getUserId();
    }

    private boolean isCategoryPermitted(NotificationPreference preference, String category) {
        if (preference == null) {
            return true;
        }
        if ("REFERRAL".equalsIgnoreCase(category)) {
            return preference.isReferralNotificationsEnabled();
        }
        if ("CREDIT_REWARD".equalsIgnoreCase(category)) {
            return preference.isCreditRewardNotificationsEnabled();
        }
        return true;
    }

    private RelatedResourceType mapResourceType(NotificationType notificationType) {
        return switch (notificationType) {
            case REFERRAL_SUBMITTED, REFERRAL_QUALIFIED, REFERRAL_COMPLETED -> RelatedResourceType.REFERRAL;
            case REFERRAL_CREDIT_AWARD_ISSUED, REFERRAL_CREDIT_AWARD_MATURED, REFERRAL_CREDIT_AWARD_EXPIRED ->
                    RelatedResourceType.CREDIT_AWARD;
            case REFERRAL_CREDIT_CONSUMED, REFERRAL_CREDIT_REFUNDED,
                 REFERRAL_CREDIT_REDEMPTION_SUCCEEDED, REFERRAL_CREDIT_REDEMPTION_FAILED ->
                    RelatedResourceType.CREDIT_TRANSACTION;
            case REFERRAL_DISPUTE_ADJUSTED -> RelatedResourceType.REFERRAL_DISPUTE;
            default -> RelatedResourceType.GENERAL;
        };
    }

    /**
     * Constructs privacy-guarded notification messages.
     * Ensures candidate private details (interview feedback, interviewer notes, rejection reasons,
     * compensation packages) are NEVER exposed to referrers.
     */
    private String buildPrivacySafeMessage(NotificationType type, Map<String, Object> payload) {
        String candidateName = payload.get("candidateName") != null ? String.valueOf(payload.get("candidateName")) : "Candidate";
        String jobTitle = payload.get("jobTitle") != null ? String.valueOf(payload.get("jobTitle")) : "the position";
        String credits = payload.get("credits") != null ? String.valueOf(payload.get("credits")) : "Hirr";
        String milestone = payload.get("milestone") != null ? String.valueOf(payload.get("milestone")) : "milestone";
        String reason = payload.get("adjustmentReason") != null ? String.valueOf(payload.get("adjustmentReason")) : "administrative review";

        return switch (type) {
            case REFERRAL_SUBMITTED -> String.format("Your referral for %s (%s) has been successfully submitted.", candidateName, jobTitle);
            case REFERRAL_QUALIFIED -> String.format("Great news! Your referred candidate %s has qualified for %s.", candidateName, jobTitle);
            case REFERRAL_COMPLETED -> String.format("Your referral for %s has completed the %s milestone.", candidateName, milestone);
            case REFERRAL_CREDIT_AWARD_ISSUED -> String.format("You have been awarded %s Hirr Credits for referral milestone %s.", credits, milestone);
            case REFERRAL_CREDIT_AWARD_MATURED -> String.format("Your pending award of %s Hirr Credits has matured and is now available in your balance.", credits);
            case REFERRAL_CREDIT_AWARD_EXPIRED -> String.format("Notice: An unspent award of %s Hirr Credits has expired.", credits);
            case REFERRAL_CREDIT_CONSUMED -> String.format("%s Hirr Credits were deducted for platform usage.", credits);
            case REFERRAL_CREDIT_REFUNDED -> String.format("%s Hirr Credits have been refunded to your wallet.", credits);
            case REFERRAL_CREDIT_REDEMPTION_SUCCEEDED -> String.format("Your redemption payout request for %s credits has completed successfully.", credits);
            case REFERRAL_CREDIT_REDEMPTION_FAILED -> String.format("Notice: Your redemption request for %s credits could not be completed and credits remain in your balance.", credits);
            case REFERRAL_DISPUTE_ADJUSTED -> String.format("An authorized credit adjustment of %s Hirr Credits was processed (%s).", credits, reason);
            default -> "You have a new update regarding your referral and Hirr Credits.";
        };
    }

    private ReferralNotificationLogResponse toLogResponse(ReferralNotificationLogEntity entity) {
        if (entity == null) return null;
        return ReferralNotificationLogResponse.builder()
                .id(entity.getId())
                .eventId(entity.getEventId())
                .notificationType(entity.getNotificationType())
                .recipientUserId(entity.getRecipientUserId())
                .recipientEmail(entity.getRecipientEmail())
                .tenantId(entity.getTenantId())
                .inAppNotificationId(entity.getInAppNotificationId())
                .inAppDelivered(entity.isInAppDelivered())
                .emailMessageId(entity.getEmailMessageId())
                .emailStatus(entity.getEmailStatus())
                .attemptCount(entity.getAttemptCount())
                .lastError(entity.getLastError())
                .idempotencyKey(entity.getIdempotencyKey())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

