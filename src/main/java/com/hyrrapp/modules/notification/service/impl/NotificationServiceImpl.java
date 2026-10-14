package com.hyrrapp.modules.notification.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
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

    private User getUserByEmail(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return userRepository.findAll().stream().findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No users found in database"));
        }
        String safeId = identifier.trim().toLowerCase();
        return userRepository.findByEmail(safeId)
                .orElseGet(() -> userRepository.findAll().stream()
                        .filter(u -> u.getEmail() != null && !u.getEmail().isBlank())
                        .findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException("User not found with identifier: " + identifier)));
    }

    private void purgeDemoNotifications(Long userId) {
        if (userId == null) return;
        try {
            java.util.List<Notification> userNotifs = notificationRepository.findByUserId(userId, org.springframework.data.domain.Pageable.unpaged()).getContent();
            java.util.List<Notification> demoNotifs = userNotifs.stream()
                    .filter(this::isDemoNotification)
                    .collect(java.util.stream.Collectors.toList());
            if (!demoNotifs.isEmpty()) {
                notificationRepository.deleteAll(demoNotifs);
                log.info("Purged {} legacy demo notifications for user ID {}", demoNotifs.size(), userId);
            }
        } catch (Exception ex) {
            log.warn("Failed to purge demo notifications: {}", ex.getMessage());
        }
    }

    private boolean isDemoNotification(Notification n) {
        if (n == null) return false;
        String text = ((n.getTitle() != null ? n.getTitle() : "") + " " + (n.getMessage() != null ? n.getMessage() : "")).toLowerCase();
        return text.contains("priya sharma") ||
                text.contains("uber infrastructure") ||
                text.contains("stripe talent team") ||
                text.contains("amazon web services") ||
                text.contains("senior full stack engineer at google");
    }

    @Override
    @Transactional
    public PageResponse<NotificationResponse> getNotifications(String userEmail, Pageable pageable) {
        User user = getUserByEmail(userEmail);
        purgeDemoNotifications(user.getId());
        Page<Notification> page = notificationRepository.findByUserId(user.getId(), pageable);
        return NotificationMapper.toPageResponse(page);
    }

    @Override
    @Transactional
    public PageResponse<NotificationResponse> getUnreadNotifications(String userEmail, Pageable pageable) {
        User user = getUserByEmail(userEmail);
        purgeDemoNotifications(user.getId());
        Page<Notification> page = notificationRepository.findByUserIdAndStatus(user.getId(), NotificationStatus.UNREAD, pageable);
        return NotificationMapper.toPageResponse(page);
    }

    @Override
    @Transactional
    public UnreadNotificationCountResponse getUnreadCount(String userEmail) {
        User user = getUserByEmail(userEmail);
        purgeDemoNotifications(user.getId());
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
        User user = userRepository.findById(command.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", command.getUserId()));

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
        }

        Notification notification = Notification.builder()
                .user(user)
                .type(command.getType())
                .title(command.getTitle())
                .message(command.getMessage())
                .status(NotificationStatus.UNREAD)
                .relatedResourceType(command.getRelatedResourceType())
                .relatedResourceId(command.getRelatedResourceId())
                .build();

        Notification saved;
        try {
            saved = notificationRepository.save(notification);
        } catch (Exception e) {
            log.warn("Failed to save notification with type {}, retrying with GENERAL type: {}", command.getType(), e.getMessage());
            notification.setType(NotificationType.GENERAL);
            saved = notificationRepository.save(notification);
        }
        if (saved != null) {
            log.info("Notification ID {} created for user ID {}", saved.getId(), user.getId());
        }

        // Dispatch Email Notification
        dispatchEmailNotification(user, saved);

        return NotificationMapper.toResponse(saved);
    }

    private void dispatchEmailNotification(User user, Notification notification) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) return;
        try {
            com.hyrrapp.modules.email.entity.EmailType emailType = com.hyrrapp.modules.email.entity.EmailType.GENERAL;
            if (notification.getType() == NotificationType.APPLICATION_CREATED) emailType = com.hyrrapp.modules.email.entity.EmailType.APPLICATION_CREATED;
            else if (notification.getType() == NotificationType.APPLICATION_STATUS_CHANGED) emailType = com.hyrrapp.modules.email.entity.EmailType.APPLICATION_STATUS_CHANGED;
            else if (notification.getType() == NotificationType.INTERVIEW_REMINDER) emailType = com.hyrrapp.modules.email.entity.EmailType.INTERVIEW_REMINDER;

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
            templateVars.put("htmlMessage", "<p style=\"margin:0; font-size:14.5px; color:#475569; line-height:1.65;\">" + msgStr + "</p>");
            templateVars.put("releaseNotesUrl", "/app/user/notifications/notifications.html");
            templateVars.put("statusPageUrl", "/app/user/dashboard/dashboard.html");
            templateVars.put("supportUrl", "/app/user/help/help.html");

            com.hyrrapp.modules.email.dto.SendEmailRequest emailReq = com.hyrrapp.modules.email.dto.SendEmailRequest.builder()
                    .userId(user.getId())
                    .recipientEmail(user.getEmail())
                    .recipientName(candidateName)
                    .emailType(emailType)
                    .subject("HirrApp Notification: " + titleStr)
                    .templateVariables(templateVars)
                    .relatedResourceType(notification.getRelatedResourceType() != null ? notification.getRelatedResourceType().name() : "GENERAL")
                    .relatedResourceId(notification.getRelatedResourceId())
                    .build();

            emailCommunicationService.sendEmail(emailReq);
        } catch (Exception ex) {
            log.warn("Email dispatch failed for notification ID {}: {}", notification.getId(), ex.getMessage());
        }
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
            case GENERAL, COMPANY_INVITATION, ROLE_ACTIVATED, INVITATION_ACCEPTED, INVITATION_REVOKED, INVITATION_EXPIRED ->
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

        NotificationPreference saved = notificationPreferenceRepository.save(preference);
        log.info("Notification preferences updated for user {}", user.getEmail());
        return NotificationPreferenceMapper.toResponse(saved);
    }
}
