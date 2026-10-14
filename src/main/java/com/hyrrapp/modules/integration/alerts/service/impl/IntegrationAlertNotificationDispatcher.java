package com.hyrrapp.modules.integration.alerts.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertIncident;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertNotificationLog;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertRule;
import com.hyrrapp.modules.integration.alerts.model.AlertNotificationStatus;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertNotificationLogRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class IntegrationAlertNotificationDispatcher {

    private final NotificationService notificationService;
    private final IntegrationAlertNotificationLogRepository notificationLogRepository;
    private final UserRepository userRepository;

    @Autowired(required = false)
    private EmailCommunicationService emailService;

    public void dispatch(IntegrationAlertIncident incident, IntegrationAlertRule rule) {
        if (incident == null) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        NotificationChannel channel = rule != null && rule.getNotificationChannel() != null
                ? rule.getNotificationChannel()
                : NotificationChannel.IN_APP;

        int cooldownMinutes = rule != null && rule.getCooldownMinutes() != null
                ? rule.getCooldownMinutes()
                : 15;

        // Check if under cooldown suppression (only if already notified once)
        if (incident.getLastNotifiedAt() != null) {
            long minutesSinceLast = ChronoUnit.MINUTES.between(incident.getLastNotifiedAt(), now);
            if (minutesSinceLast < cooldownMinutes) {
                log.info("Alert notification suppressed by cooldown ({} min remaining) for incident: {}",
                        cooldownMinutes - minutesSinceLast, incident.getFingerprint());

                if (notificationLogRepository != null && incident.getId() != null) {
                    notificationLogRepository.save(IntegrationAlertNotificationLog.builder()
                            .incidentId(incident.getId())
                            .userId(incident.getUserId())
                            .channel(channel)
                            .recipient(String.valueOf(incident.getUserId()))
                            .status(AlertNotificationStatus.SUPPRESSED_COOLDOWN)
                            .subject(incident.getTitle())
                            .errorMessage("Notification suppressed by cooldown (" + cooldownMinutes + "m window)")
                            .sentAt(now)
                            .build());
                }
                return;
            }
        }

        // Dispatch In-App Notification
        if (channel == NotificationChannel.IN_APP || channel == NotificationChannel.BOTH) {
            dispatchInApp(incident, now);
        }

        // Dispatch Email Notification
        if (channel == NotificationChannel.EMAIL || channel == NotificationChannel.BOTH) {
            dispatchEmail(incident, now);
        }

        incident.setLastNotifiedAt(now);
    }

    private void dispatchInApp(IntegrationAlertIncident incident, LocalDateTime now) {
        if (incident.getUserId() == null || notificationService == null) {
            return;
        }

        try {
            String title = String.format("[%s] %s", incident.getSeverity(), incident.getTitle());
            String message = incident.getSummary() != null && !incident.getSummary().isBlank()
                    ? incident.getSummary()
                    : "Integration operational condition triggered an alert.";

            notificationService.createNotification(CreateNotificationCommand.builder()
                    .userId(incident.getUserId())
                    .type(NotificationType.GENERAL)
                    .title(title.length() > 200 ? title.substring(0, 197) + "..." : title)
                    .message(message.length() > 2000 ? message.substring(0, 1997) + "..." : message)
                    .relatedResourceType(RelatedResourceType.GENERAL)
                    .relatedResourceId(incident.getId())
                    .build());

            if (notificationLogRepository != null && incident.getId() != null) {
                notificationLogRepository.save(IntegrationAlertNotificationLog.builder()
                        .incidentId(incident.getId())
                        .userId(incident.getUserId())
                        .channel(NotificationChannel.IN_APP)
                        .recipient(String.valueOf(incident.getUserId()))
                        .status(AlertNotificationStatus.SENT)
                        .subject(title)
                        .sentAt(now)
                        .build());
            }
        } catch (Exception e) {
            log.warn("Failed to dispatch in-app notification for alert {}: {}", incident.getId(), e.getMessage());
            if (notificationLogRepository != null && incident.getId() != null) {
                notificationLogRepository.save(IntegrationAlertNotificationLog.builder()
                        .incidentId(incident.getId())
                        .userId(incident.getUserId())
                        .channel(NotificationChannel.IN_APP)
                        .recipient(String.valueOf(incident.getUserId()))
                        .status(AlertNotificationStatus.FAILED)
                        .subject(incident.getTitle())
                        .errorMessage("In-app notification dispatch error: " + e.getMessage())
                        .sentAt(now)
                        .build());
            }
        }
    }

    private void dispatchEmail(IntegrationAlertIncident incident, LocalDateTime now) {
        if (incident.getUserId() == null) {
            return;
        }

        String recipientEmail = null;
        if (userRepository != null) {
            Optional<User> userOpt = userRepository.findById(incident.getUserId());
            if (userOpt.isPresent()) {
                recipientEmail = userOpt.get().getEmail();
            }
        }

        if (recipientEmail == null || recipientEmail.isBlank()) {
            if (notificationLogRepository != null && incident.getId() != null) {
                notificationLogRepository.save(IntegrationAlertNotificationLog.builder()
                        .incidentId(incident.getId())
                        .userId(incident.getUserId())
                        .channel(NotificationChannel.EMAIL)
                        .recipient("unknown")
                        .status(AlertNotificationStatus.SKIPPED_PREFERENCE)
                        .subject(incident.getTitle())
                        .errorMessage("No valid email address found for user ID " + incident.getUserId())
                        .sentAt(now)
                        .build());
            }
            return;
        }

        if (emailService == null) {
            if (notificationLogRepository != null && incident.getId() != null) {
                notificationLogRepository.save(IntegrationAlertNotificationLog.builder()
                        .incidentId(incident.getId())
                        .userId(incident.getUserId())
                        .channel(NotificationChannel.EMAIL)
                        .recipient(recipientEmail)
                        .status(AlertNotificationStatus.SKIPPED_PREFERENCE)
                        .subject(incident.getTitle())
                        .errorMessage("Email communication service is not configured or disabled.")
                        .sentAt(now)
                        .build());
            }
            return;
        }

        try {
            String subject = String.format("[HirrApp Alert] %s: %s", incident.getSeverity(), incident.getTitle());
            emailService.sendEmail(SendEmailRequest.builder()
                    .userId(incident.getUserId())
                    .recipientEmail(recipientEmail)
                    .emailType(EmailType.GENERAL)
                    .subject(subject)
                    .templateVariables(Map.of(
                            "title", incident.getTitle(),
                            "severity", incident.getSeverity().name(),
                            "summary", incident.getSummary() != null ? incident.getSummary() : "",
                            "componentType", incident.getComponentType(),
                            "componentName", incident.getComponentName() != null ? incident.getComponentName() : ""
                    ))
                    .build());

            if (notificationLogRepository != null && incident.getId() != null) {
                notificationLogRepository.save(IntegrationAlertNotificationLog.builder()
                        .incidentId(incident.getId())
                        .userId(incident.getUserId())
                        .channel(NotificationChannel.EMAIL)
                        .recipient(recipientEmail)
                        .status(AlertNotificationStatus.SENT)
                        .subject(subject)
                        .sentAt(now)
                        .build());
            }
        } catch (Exception e) {
            log.warn("Failed to dispatch email notification for alert {}: {}", incident.getId(), e.getMessage());
            if (notificationLogRepository != null && incident.getId() != null) {
                notificationLogRepository.save(IntegrationAlertNotificationLog.builder()
                        .incidentId(incident.getId())
                        .userId(incident.getUserId())
                        .channel(NotificationChannel.EMAIL)
                        .recipient(recipientEmail)
                        .status(AlertNotificationStatus.FAILED)
                        .subject(incident.getTitle())
                        .errorMessage("Email dispatch failure: " + e.getMessage())
                        .sentAt(now)
                        .build());
            }
        }
    }
}
