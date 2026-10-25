package com.hyrrapp.notification.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.dto.*;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.EmailNotificationService;
import com.hyrrapp.notification.service.NotificationService;
import com.hyrrapp.notification.service.RealtimeNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository preferenceRepository;
    private final EmailNotificationService emailNotificationService;
    private final RealtimeNotificationService realtimeNotificationService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getNotifications(Long userId, Pageable pageable) {
        Page<Notification> page = notificationRepository.findByUserId(userId, pageable);
        return PageResponse.of(page, NotificationResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> getUnreadNotifications(Long userId, Pageable pageable) {
        Page<Notification> page = notificationRepository.findByUserIdAndStatus(userId, NotificationStatus.UNREAD, pageable);
        return PageResponse.of(page, NotificationResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadNotificationCountResponse getUnreadCount(Long userId) {
        long count = notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.UNREAD);
        return UnreadNotificationCountResponse.builder().count(count).build();
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationResponse getNotificationById(Long id, Long userId) {
        Notification notification = notificationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));
        return NotificationResponse.fromEntity(notification);
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(Long id, Long userId) {
        Notification notification = notificationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        if (notification.getStatus() == NotificationStatus.UNREAD) {
            notification.setStatus(NotificationStatus.READ);
            notification.setReadAt(LocalDateTime.now());
            notification = notificationRepository.save(notification);
            log.info("User ID {} marked notification {} as READ", userId, id);

            long unread = notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.UNREAD);
            realtimeNotificationService.sendUnreadCountUpdate(userId, unread);
        }

        return NotificationResponse.fromEntity(notification);
    }

    @Override
    @Transactional
    public int markAllAsRead(Long userId) {
        int count = notificationRepository.markAllAsReadByUserId(userId, LocalDateTime.now());
        log.info("User ID {} marked {} notifications as READ", userId, count);
        realtimeNotificationService.sendUnreadCountUpdate(userId, 0L);
        return count;
    }

    @Override
    @Transactional
    public void deleteNotification(Long id, Long userId) {
        Notification notification = notificationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        notificationRepository.delete(notification);
        log.info("User ID {} deleted notification {}", userId, id);

        long unread = notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.UNREAD);
        realtimeNotificationService.sendUnreadCountUpdate(userId, unread);
    }

    @Override
    @Transactional
    public NotificationResponse createNotification(CreateNotificationCommand command) {
        if (command == null || command.getUserId() == null || command.getType() == null) {
            throw new IllegalArgumentException("Notification command and recipient/type are required");
        }

        Long userId = command.getUserId();

        // Idempotency check
        if (command.getIdempotencyKey() != null && !command.getIdempotencyKey().isBlank()) {
            Optional<Notification> existing = notificationRepository.findByIdempotencyKey(command.getIdempotencyKey());
            if (existing.isPresent()) {
                return NotificationResponse.fromEntity(existing.get());
            }
        }

        // Preference check
        Optional<NotificationPreference> prefOpt = preferenceRepository.findByUserId(userId);
        if (prefOpt.isPresent()) {
            NotificationPreference pref = prefOpt.get();
            if (!pref.isEnabled()) {
                log.debug("Notifications globally disabled for user ID: {}", userId);
                return null;
            }
            if (!isCategoryEnabled(pref, command.getType())) {
                log.debug("Notification type {} disabled in preferences for user ID: {}", command.getType(), userId);
                return null;
            }
            if (!pref.isInAppNotificationsEnabled()) {
                log.debug("In-app notifications disabled for user ID: {}", userId);
                if (pref.isEmailNotificationsEnabled()) {
                    Notification synthetic = Notification.builder()
                            .userId(userId)
                            .userEmail(command.getUserEmail())
                            .type(command.getType())
                            .title(command.getTitle())
                            .message(command.getMessage())
                            .status(NotificationStatus.UNREAD)
                            .relatedResourceType(command.getRelatedResourceType())
                            .relatedResourceId(command.getRelatedResourceId())
                            .idempotencyKey(command.getIdempotencyKey())
                            .build();
                    String email = command.getRecipientEmail() != null ? command.getRecipientEmail() : command.getUserEmail();
                    emailNotificationService.dispatchEmail(userId, email, synthetic);
                }
                return null;
            }
        }

        Notification notification = Notification.builder()
                .userId(userId)
                .userEmail(command.getUserEmail())
                .type(command.getType())
                .title(command.getTitle())
                .message(command.getMessage())
                .status(NotificationStatus.UNREAD)
                .relatedResourceType(command.getRelatedResourceType())
                .relatedResourceId(command.getRelatedResourceId())
                .idempotencyKey(command.getIdempotencyKey())
                .build();

        Notification saved = notificationRepository.save(notification);
        log.info("Notification ID {} created for user ID {}", saved.getId(), userId);

        NotificationResponse response = NotificationResponse.fromEntity(saved);

        // Multi-channel dispatch: Email
        boolean emailEnabled = prefOpt.map(NotificationPreference::isEmailNotificationsEnabled).orElse(true);
        if (emailEnabled) {
            String email = command.getRecipientEmail() != null ? command.getRecipientEmail() : command.getUserEmail();
            emailNotificationService.dispatchEmail(userId, email, saved);
        }

        // Multi-channel dispatch: Real-time WebSocket
        realtimeNotificationService.sendRealtimeNotification(userId, response);
        long unread = notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.UNREAD);
        realtimeNotificationService.sendUnreadCountUpdate(userId, unread);

        return response;
    }

    private boolean isCategoryEnabled(NotificationPreference pref, NotificationType type) {
        if (type == null) {
            return true;
        }
        return switch (type) {
            case APPLICATION_CREATED -> pref.isApplicationNotificationsEnabled();
            case APPLICATION_STATUS_CHANGED -> pref.isApplicationStatusNotificationsEnabled();
            case INTERVIEW_CREATED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED, INTERVIEW_COMPLETED, INTERVIEW_NO_SHOW ->
                    pref.isInterviewNotificationsEnabled();
            case INTERVIEW_REMINDER -> pref.isInterviewReminderNotificationsEnabled();
            case CALENDAR_EVENT_CREATED, CALENDAR_EVENT_UPDATED, CALENDAR_EVENT_RESCHEDULED,
                 CALENDAR_EVENT_CANCELLED, CALENDAR_PARTICIPANT_INVITED, CALENDAR_INVITATION_ACCEPTED,
                 CALENDAR_INVITATION_DECLINED, CALENDAR_ATTENDANCE_RECORDED ->
                    pref.isCalendarEventNotificationsEnabled();
            case CALENDAR_EVENT_REMINDER ->
                    pref.isCalendarReminderNotificationsEnabled();
            case VERIFICATION_CASE_CREATED, VERIFICATION_STARTED, VERIFICATION_STAGE_AVAILABLE,
                    VERIFICATION_STAGE_SUBMITTED, VERIFICATION_STAGE_APPROVED, VERIFICATION_STAGE_REJECTED,
                    VERIFICATION_ACTION_REQUIRED, VERIFICATION_STATUS_CHANGED, VERIFICATION_COMPLETED,
                    VERIFICATION_EVIDENCE_UPLOADED, CORRECTION_REQUEST_CREATED, CORRECTION_REQUEST_UPDATED,
                    CORRECTION_RESPONSE_SUBMITTED, VERIFICATION_RESUBMITTED, ADDITIONAL_CORRECTION_REQUIRED,
                    VERIFICATION_CASE_ASSIGNED, VERIFICATION_REVIEWER_REASSIGNED,
                    VERIFICATION_REVIEWER_ACTION_REQUIRED, VERIFICATION_MESSAGE_RECEIVED,
                    CLARIFICATION_REQUESTED, COMPANY_APPROVED, COMPANY_VERIFICATION_REJECTED,
                    COMPANY_SUSPENDED, COMPANY_STATUS_CHANGED, COMPANY_REGISTRATION_RECEIVED,
                    VERIFICATION_REVERIFICATION_REQUIRED ->
                    pref.isVerificationNotificationsEnabled();
            case VERIFICATION_SLA_WARNING, VERIFICATION_SLA_BREACHED, VERIFICATION_ESCALATED ->
                    pref.isDeadlineReminderNotificationsEnabled();
            case GENERAL, COMPANY_INVITATION, ROLE_ACTIVATED, INVITATION_ACCEPTED, INVITATION_REVOKED, INVITATION_EXPIRED,
                    EMAIL_VERIFICATION_COMPLETED, NETWORK_NEW_FOLLOWER, NETWORK_COMPANY_FOLLOWER ->
                    pref.isGeneralNotificationsEnabled();
            default -> true;
        };
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationPreferenceResponse getPreferences(Long userId) {
        NotificationPreference preference = preferenceRepository.findByUserId(userId).orElse(null);
        return NotificationPreferenceResponse.fromEntity(preference);
    }

    @Override
    @Transactional
    public NotificationPreferenceResponse updatePreferences(Long userId, UpdateNotificationPreferenceRequest request) {
        NotificationPreference preference = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> NotificationPreference.builder().userId(userId).build());

        preference.setEnabled(Boolean.TRUE.equals(request.getEnabled()));
        preference.setApplicationNotificationsEnabled(Boolean.TRUE.equals(request.getApplicationNotificationsEnabled()));
        preference.setApplicationStatusNotificationsEnabled(Boolean.TRUE.equals(request.getApplicationStatusNotificationsEnabled()));
        preference.setInterviewNotificationsEnabled(Boolean.TRUE.equals(request.getInterviewNotificationsEnabled()));
        preference.setInterviewReminderNotificationsEnabled(Boolean.TRUE.equals(request.getInterviewReminderNotificationsEnabled()));
        preference.setGeneralNotificationsEnabled(Boolean.TRUE.equals(request.getGeneralNotificationsEnabled()));

        if (request.getEmailNotificationsEnabled() != null) {
            preference.setEmailNotificationsEnabled(request.getEmailNotificationsEnabled());
        }
        if (request.getInAppNotificationsEnabled() != null) {
            preference.setInAppNotificationsEnabled(request.getInAppNotificationsEnabled());
        }
        if (request.getVerificationNotificationsEnabled() != null) {
            preference.setVerificationNotificationsEnabled(request.getVerificationNotificationsEnabled());
        }
        if (request.getDeadlineReminderNotificationsEnabled() != null) {
            preference.setDeadlineReminderNotificationsEnabled(request.getDeadlineReminderNotificationsEnabled());
        }
        if (request.getCalendarEventNotificationsEnabled() != null) {
            preference.setCalendarEventNotificationsEnabled(request.getCalendarEventNotificationsEnabled());
        }
        if (request.getCalendarReminderNotificationsEnabled() != null) {
            preference.setCalendarReminderNotificationsEnabled(request.getCalendarReminderNotificationsEnabled());
        }
        if (request.getCalendarReminderLeadTimeMinutes() != null) {
            preference.setCalendarReminderLeadTimeMinutes(request.getCalendarReminderLeadTimeMinutes());
        }

        NotificationPreference saved = preferenceRepository.save(preference);
        log.info("Notification preferences updated for user ID {}", userId);
        return NotificationPreferenceResponse.fromEntity(saved);
    }
}
