package com.hyrrapp.modules.notification.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.persistence.PostgresIdempotentInsert;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationPreferenceResponse;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.dto.UnreadNotificationCountResponse;
import com.hyrrapp.modules.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.mapper.NotificationMapper;
import com.hyrrapp.modules.notification.mapper.NotificationPreferenceMapper;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.notification.service.NotificationSsePublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.email.service.EmailCommunicationService emailCommunicationService;
    private final PostgresIdempotentInsert idempotentInsert;
    private final NotificationSsePublisher ssePublisher;

    private User getUserByEmail(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new ResourceNotFoundException("Authenticated user is required");
        }
        String safeId = identifier.trim().toLowerCase();
        return userRepository.findByEmail(safeId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with identifier: " + identifier));
    }

    @Override
    @Transactional
    public PageResponse<NotificationResponse> getNotifications(String userEmail, Pageable pageable) {
        User user = getUserByEmail(userEmail);
        Page<Notification> page = notificationRepository.findByUserId(user.getId(), pageable);
        return NotificationMapper.toPageResponse(page);
    }

    @Override
    @Transactional
    public PageResponse<NotificationResponse> getUnreadNotifications(String userEmail, Pageable pageable) {
        User user = getUserByEmail(userEmail);
        Page<Notification> page = notificationRepository.findByUserIdAndStatus(user.getId(), NotificationStatus.UNREAD, pageable);
        return NotificationMapper.toPageResponse(page);
    }

    @Override
    @Transactional
    public UnreadNotificationCountResponse getUnreadCount(String userEmail) {
        User user = getUserByEmail(userEmail);
        long count = notificationRepository.countByUserIdAndStatus(user.getId(), NotificationStatus.UNREAD);
        return UnreadNotificationCountResponse.builder()
                .count(count)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationResponse getNotificationById(Long id, String userEmail) {
        User user = getUserByEmail(userEmail);
        Notification notification = notificationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));
        return NotificationMapper.toResponse(notification);
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(Long id, String userEmail) {
        User user = getUserByEmail(userEmail);
        Notification notification = notificationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        if (notification.getStatus() == NotificationStatus.UNREAD) {
            notification.setStatus(NotificationStatus.READ);
            notification.setReadAt(LocalDateTime.now());
            notification = notificationRepository.save(notification);
            log.info("User {} marked notification ID {} as READ", user.getEmail(), id);
        }

        return NotificationMapper.toResponse(notification);
    }

    @Override
    @Transactional
    public NotificationResponse markAsUnread(Long id, String userEmail) {
        User user = getUserByEmail(userEmail);
        Notification notification = notificationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        if (notification.getStatus() != NotificationStatus.UNREAD) {
            notification.setStatus(NotificationStatus.UNREAD);
            notification.setReadAt(null);
            notification = notificationRepository.save(notification);
            log.info("User {} marked notification ID {} as UNREAD", user.getEmail(), id);
        }

        return NotificationMapper.toResponse(notification);
    }

    @Override
    @Transactional
    public int markAllAsRead(String userEmail) {
        User user = getUserByEmail(userEmail);
        int updatedCount = notificationRepository.markAllAsReadByUserId(user.getId(), LocalDateTime.now());
        log.info("User {} marked {} notifications as READ", user.getEmail(), updatedCount);
        return updatedCount;
    }

    @Override
    @Transactional
    public void deleteNotification(Long id, String userEmail) {
        User user = getUserByEmail(userEmail);
        Notification notification = notificationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification", "id", id));

        notificationRepository.delete(notification);
        log.info("User {} deleted notification ID {}", user.getEmail(), id);
    }

    @Override
    @Transactional
    public NotificationResponse createNotification(CreateNotificationCommand command) {
        if (command == null || command.getUserId() == null || command.getType() == null) {
            throw new IllegalArgumentException("Notification command and recipient/type are required");
        }
        User user = userRepository.findById(command.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", command.getUserId()));

        if (command.getIdempotencyKey() != null && !command.getIdempotencyKey().isBlank()) {
            Optional<Notification> existing = notificationRepository.findByIdempotencyKey(command.getIdempotencyKey());
            if (existing.isPresent()) {
                return NotificationMapper.toResponse(existing.get());
            }
        }

        Optional<NotificationPreference> prefOpt = notificationPreferenceRepository.findByUserId(user.getId());
        if (prefOpt.isPresent()) {
            NotificationPreference pref = prefOpt.get();
            if (!pref.isEnabled()) {
                log.debug("Notifications globally disabled for user ID: {}", user.getId());
                return null;
            }
            if (!isCategoryEnabled(pref, command.getType())) {
                log.debug("Notification type {} disabled in preferences for user ID: {}", command.getType(), user.getId());
                return null;
            }
            if (!pref.isInAppNotificationsEnabled()) {
                log.debug("In-app notifications disabled for user ID: {}", user.getId());
                if (pref.isEmailNotificationsEnabled()) {
                    Notification synthetic = Notification.builder()
                            .user(user)
                            .type(command.getType())
                            .title(command.getTitle())
                            .message(command.getMessage())
                            .status(NotificationStatus.UNREAD)
                            .relatedResourceType(command.getRelatedResourceType())
                            .relatedResourceId(command.getRelatedResourceId())
                            .idempotencyKey(command.getIdempotencyKey())
                            .build();
                    dispatchEmailNotification(user, synthetic);
                }
                return null;
            }
        }

        Notification notification = Notification.builder()
                .user(user)
                .type(command.getType())
                .title(command.getTitle())
                .message(command.getMessage())
                .status(NotificationStatus.UNREAD)
                .relatedResourceType(command.getRelatedResourceType())
                .relatedResourceId(command.getRelatedResourceId())
                .idempotencyKey(command.getIdempotencyKey())
                .build();

        PostgresIdempotentInsert.InsertResult insertResult = idempotentInsert == null
                ? null : idempotentInsert.notification(notification);
        if (insertResult != null && insertResult.handled()) {
            if (insertResult.insertedId().isEmpty()) {
                Notification existing = notificationRepository.findByIdempotencyKey(command.getIdempotencyKey())
                        .orElseThrow(() -> new IllegalStateException(
                                "Idempotency conflict occurred but the winning notification is not visible"));
                return NotificationMapper.toResponse(existing);
            }
            notification = notificationRepository.findById(insertResult.insertedId().getAsLong())
                    .orElseThrow(() -> new IllegalStateException("Inserted notification could not be reloaded"));
        } else {
            notification = notificationRepository.save(notification);
        }
        Notification saved = notification;
        if (saved != null) {
            log.info("Notification ID {} created for user ID {}", saved.getId(), user.getId());
        }

        // Dispatch Email Notification
        dispatchEmailNotification(user, saved);

        NotificationResponse response = NotificationMapper.toResponse(saved);
        if (ssePublisher != null) {
            ssePublisher.publish(user.getEmail(), response);
        }
        return response;
    }

    private void dispatchEmailNotification(User user, Notification notification) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) return;
        Optional<NotificationPreference> prefOpt = notificationPreferenceRepository.findByUserId(user.getId());
        if (prefOpt.isPresent()) {
            NotificationPreference pref = prefOpt.get();
            if (!pref.isEnabled() || !pref.isEmailNotificationsEnabled() || !isCategoryEnabled(pref, notification.getType())) {
                log.debug("Email delivery suppressed by preferences for user ID: {}, type: {}", user.getId(), notification.getType());
                return;
            }
        }
        com.hyrrapp.modules.email.entity.EmailType emailType = com.hyrrapp.modules.email.entity.EmailType.GENERAL;
        if (notification.getType() == NotificationType.APPLICATION_CREATED) emailType = com.hyrrapp.modules.email.entity.EmailType.APPLICATION_CREATED;
        else if (notification.getType() == NotificationType.APPLICATION_STATUS_CHANGED) emailType = com.hyrrapp.modules.email.entity.EmailType.APPLICATION_STATUS_CHANGED;
        else if (notification.getType() == NotificationType.APPLICATION_WITHDRAWN) emailType = com.hyrrapp.modules.email.entity.EmailType.APPLICATION_WITHDRAWN;
        else if (notification.getType() == NotificationType.RECRUITER_ASSIGNED) emailType = com.hyrrapp.modules.email.entity.EmailType.RECRUITER_ASSIGNED;
        else if (notification.getType() == NotificationType.JOB_ALERT) emailType = com.hyrrapp.modules.email.entity.EmailType.JOB_ALERT;
        else if (notification.getType() == NotificationType.JOB_CLOSING_SOON) emailType = com.hyrrapp.modules.email.entity.EmailType.JOB_CLOSING_SOON;
        else if (notification.getType() == NotificationType.JOB_PUBLISHED) emailType = com.hyrrapp.modules.email.entity.EmailType.JOB_PUBLISHED;
        else if (notification.getType() == NotificationType.JOB_EXPIRED) emailType = com.hyrrapp.modules.email.entity.EmailType.JOB_EXPIRED;
        else if (notification.getType() == NotificationType.INTERVIEW_CREATED) emailType = com.hyrrapp.modules.email.entity.EmailType.INTERVIEW_CREATED;
        else if (notification.getType() == NotificationType.INTERVIEW_RESCHEDULED) emailType = com.hyrrapp.modules.email.entity.EmailType.INTERVIEW_RESCHEDULED;
        else if (notification.getType() == NotificationType.INTERVIEW_CANCELLED) emailType = com.hyrrapp.modules.email.entity.EmailType.INTERVIEW_CANCELLED;
        else if (notification.getType() == NotificationType.INTERVIEW_REMINDER) emailType = com.hyrrapp.modules.email.entity.EmailType.INTERVIEW_REMINDER;
        else if (notification.getType() == NotificationType.COMPANY_APPROVED) emailType = com.hyrrapp.modules.email.entity.EmailType.COMPANY_APPROVED;
        else if (notification.getType() == NotificationType.COMPANY_VERIFICATION_REJECTED) emailType = com.hyrrapp.modules.email.entity.EmailType.COMPANY_REJECTED;
        else if (notification.getType() == NotificationType.VERIFICATION_STAGE_SUBMITTED) emailType = com.hyrrapp.modules.email.entity.EmailType.VERIFICATION_SUBMITTED;
        else if (notification.getType() == NotificationType.VERIFICATION_RESUBMITTED) emailType = com.hyrrapp.modules.email.entity.EmailType.VERIFICATION_RESUBMITTED;
        else if (notification.getType() == NotificationType.VERIFICATION_ACTION_REQUIRED || notification.getType() == NotificationType.CORRECTION_REQUEST_CREATED)
            emailType = com.hyrrapp.modules.email.entity.EmailType.COMPANY_VERIFICATION_ACTION_REQUIRED;
        else if (notification.getType() == NotificationType.VERIFICATION_CASE_ASSIGNED) emailType = com.hyrrapp.modules.email.entity.EmailType.VERIFICATION_ASSIGNED;
        else if (notification.getType() == NotificationType.VERIFICATION_REVIEWER_REASSIGNED) emailType = com.hyrrapp.modules.email.entity.EmailType.VERIFICATION_REASSIGNED;
        else if (notification.getType() == NotificationType.VERIFICATION_SLA_WARNING) emailType = com.hyrrapp.modules.email.entity.EmailType.VERIFICATION_DEADLINE_APPROACHING;
        else if (notification.getType() == NotificationType.VERIFICATION_SLA_BREACHED) emailType = com.hyrrapp.modules.email.entity.EmailType.VERIFICATION_OVERDUE;
        else if (notification.getType() == NotificationType.VERIFICATION_ESCALATED) emailType = com.hyrrapp.modules.email.entity.EmailType.VERIFICATION_ESCALATED;
        else if (notification.getType() == NotificationType.VERIFICATION_REVERIFICATION_REQUIRED) emailType = com.hyrrapp.modules.email.entity.EmailType.VERIFICATION_REVERIFICATION_REQUIRED;
        else if (notification.getType() == NotificationType.CALENDAR_EVENT_CREATED) emailType = com.hyrrapp.modules.email.entity.EmailType.CALENDAR_EVENT_CREATED;
        else if (notification.getType() == NotificationType.CALENDAR_EVENT_UPDATED) emailType = com.hyrrapp.modules.email.entity.EmailType.CALENDAR_EVENT_UPDATED;
        else if (notification.getType() == NotificationType.CALENDAR_EVENT_RESCHEDULED) emailType = com.hyrrapp.modules.email.entity.EmailType.CALENDAR_EVENT_RESCHEDULED;
        else if (notification.getType() == NotificationType.CALENDAR_EVENT_CANCELLED) emailType = com.hyrrapp.modules.email.entity.EmailType.CALENDAR_EVENT_CANCELLED;
        else if (notification.getType() == NotificationType.CALENDAR_EVENT_REMINDER) emailType = com.hyrrapp.modules.email.entity.EmailType.CALENDAR_EVENT_REMINDER;
        else if (notification.getType() == NotificationType.CALENDAR_PARTICIPANT_INVITED) emailType = com.hyrrapp.modules.email.entity.EmailType.CALENDAR_PARTICIPANT_INVITED;
        else if (notification.getType() == NotificationType.CALENDAR_INVITATION_ACCEPTED) emailType = com.hyrrapp.modules.email.entity.EmailType.CALENDAR_INVITATION_ACCEPTED;
        else if (notification.getType() == NotificationType.CALENDAR_INVITATION_DECLINED) emailType = com.hyrrapp.modules.email.entity.EmailType.CALENDAR_INVITATION_DECLINED;
        else if (notification.getType() == NotificationType.REFERRAL_SUBMITTED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_SUBMITTED;
        else if (notification.getType() == NotificationType.REFERRAL_QUALIFIED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_QUALIFIED;
        else if (notification.getType() == NotificationType.REFERRAL_COMPLETED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_COMPLETED;
        else if (notification.getType() == NotificationType.REFERRAL_CREDIT_AWARD_ISSUED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_CREDIT_AWARD_ISSUED;
        else if (notification.getType() == NotificationType.REFERRAL_CREDIT_AWARD_MATURED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_CREDIT_AWARD_MATURED;
        else if (notification.getType() == NotificationType.REFERRAL_CREDIT_AWARD_EXPIRED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_CREDIT_AWARD_EXPIRED;
        else if (notification.getType() == NotificationType.REFERRAL_CREDIT_CONSUMED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_CREDIT_CONSUMED;
        else if (notification.getType() == NotificationType.REFERRAL_CREDIT_REFUNDED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_CREDIT_REFUNDED;
        else if (notification.getType() == NotificationType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_CREDIT_REDEMPTION_SUCCEEDED;
        else if (notification.getType() == NotificationType.REFERRAL_CREDIT_REDEMPTION_FAILED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_CREDIT_REDEMPTION_FAILED;
        else if (notification.getType() == NotificationType.REFERRAL_DISPUTE_ADJUSTED) emailType = com.hyrrapp.modules.email.entity.EmailType.REFERRAL_DISPUTE_ADJUSTED;

        String candidateName = user.getName() != null && !user.getName().isBlank() ? user.getName() : user.getEmail();
        String titleStr = notification.getTitle() != null ? notification.getTitle() : "New Notification";
        String msgStr = notification.getMessage() != null ? notification.getMessage() : "";

        java.util.Map<String, Object> templateVars = new java.util.HashMap<>();
        templateVars.put("userName", candidateName);
        templateVars.put("name", candidateName);
        templateVars.put("recipientName", candidateName);
        templateVars.put("toEmail", user.getEmail());
        templateVars.put("title", titleStr);
        templateVars.put("noticeTitle", titleStr);
        templateVars.put("noticeRef", "NTF-" + (notification.getId() != null ? notification.getId() : System.currentTimeMillis() % 10000));
        templateVars.put("noticePriority", "Standard");
        templateVars.put("message", msgStr);
        templateVars.put("htmlMessage", "<p style=\"margin:0; font-size:14.5px; color:#475569; line-height:1.65;\">" + escapeHtml(msgStr) + "</p>");
        templateVars.put("releaseNotesUrl", "/app/user/notifications/notifications.html");
        templateVars.put("statusPageUrl", "/app/user/dashboard/dashboard.html");
        templateVars.put("supportUrl", "/app/user/help/help.html");

        try {
            emailCommunicationService.sendEmail(com.hyrrapp.modules.email.dto.SendEmailRequest.builder()
                    .userId(user.getId())
                    .recipientEmail(user.getEmail())
                    .recipientName(candidateName)
                    .emailType(emailType)
                    .subject(titleStr)
                    .templateVariables(templateVars)
                    .relatedResourceType(notification.getRelatedResourceType() != null ? notification.getRelatedResourceType().name() : null)
                    .relatedResourceId(notification.getRelatedResourceId())
                    .idempotencyKey(notification.getIdempotencyKey() != null ? "email-" + notification.getIdempotencyKey() : null)
                    .build());
            log.info("Dispatched notification email of type {} to {}", emailType, user.getEmail());
        } catch (Exception ex) {
            log.warn("Failed to dispatch email for notification {}: {}", notification.getId(), ex.getMessage());
        }
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private boolean isCategoryEnabled(NotificationPreference pref, NotificationType type) {
        if (type == null) {
            return true;
        }
        return switch (type) {
            case APPLICATION_CREATED, APPLICATION_WITHDRAWN, RECRUITER_ASSIGNED -> pref.isApplicationNotificationsEnabled();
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
            case REFERRAL_SUBMITTED, REFERRAL_QUALIFIED, REFERRAL_COMPLETED ->
                    pref.isReferralNotificationsEnabled();
            case REFERRAL_CREDIT_AWARD_ISSUED, REFERRAL_CREDIT_AWARD_MATURED, REFERRAL_CREDIT_AWARD_EXPIRED,
                 REFERRAL_CREDIT_CONSUMED, REFERRAL_CREDIT_REFUNDED, REFERRAL_CREDIT_REDEMPTION_SUCCEEDED,
                 REFERRAL_CREDIT_REDEMPTION_FAILED, REFERRAL_DISPUTE_ADJUSTED ->
                    pref.isCreditRewardNotificationsEnabled();
            case GENERAL, JOB_ALERT, JOB_PUBLISHED, JOB_CLOSING_SOON, JOB_EXPIRED, COMPANY_INVITATION, ROLE_ACTIVATED, INVITATION_ACCEPTED, INVITATION_REVOKED, INVITATION_EXPIRED,
                    EMAIL_VERIFICATION_COMPLETED, NETWORK_NEW_FOLLOWER, NETWORK_COMPANY_FOLLOWER ->
                    pref.isGeneralNotificationsEnabled();
            default -> true;
        };
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationPreferenceResponse getPreferences(String userEmail) {
        User user = getUserByEmail(userEmail);
        NotificationPreference preference = notificationPreferenceRepository.findByUserId(user.getId())
                .orElse(null);
        return NotificationPreferenceMapper.toResponse(preference);
    }

    @Override
    @Transactional
    public NotificationPreferenceResponse updatePreferences(String userEmail, UpdateNotificationPreferenceRequest request) {
        User user = getUserByEmail(userEmail);
        NotificationPreference preference = notificationPreferenceRepository.findByUserId(user.getId())
                .orElseGet(() -> NotificationPreference.builder().user(user).build());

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
        if (request.getReferralNotificationsEnabled() != null) {
            preference.setReferralNotificationsEnabled(request.getReferralNotificationsEnabled());
        }
        if (request.getCreditRewardNotificationsEnabled() != null) {
            preference.setCreditRewardNotificationsEnabled(request.getCreditRewardNotificationsEnabled());
        }

        NotificationPreference saved = notificationPreferenceRepository.save(preference);
        log.info("Notification preferences updated for user {}", user.getEmail());
        return NotificationPreferenceMapper.toResponse(saved);
    }
}
