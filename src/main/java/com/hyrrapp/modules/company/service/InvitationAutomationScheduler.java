package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.config.InvitationProperties;
import com.hyrrapp.modules.company.entity.ActivationStatus;
import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.InvitationStatus;
import com.hyrrapp.modules.company.entity.RoleActivationProfile;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.RoleActivationProfileRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class InvitationAutomationScheduler {

    private final CompanyInvitationRepository invitationRepository;
    private final RoleActivationProfileRepository roleActivationProfileRepository;
    private final EmailCommunicationService emailCommunicationService;
    private final NotificationService notificationService;
    private final com.hyrrapp.modules.auth.repository.UserRepository userRepository;
    private final InvitationProperties invitationProperties;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    /**
     * Send reminder emails for pending invitations created >= 3 days ago.
     * Runs every hour.
     */
    @Scheduled(cron = "${hirr.invitations.reminder-cron:0 0 * * * *}")
    @Transactional
    public void processReminders() {
        int reminderDays = invitationProperties.getReminderDays();
        LocalDateTime cutoff = LocalDateTime.now().minusDays(reminderDays);

        List<CompanyInvitation> eligibleInvitations = invitationRepository
                .findAllByStatusAndCreatedAtBeforeAndReminderSentAtIsNull(InvitationStatus.PENDING, cutoff);

        if (eligibleInvitations.isEmpty()) {
            return;
        }

        log.info("Found {} pending invitations eligible for reminder email", eligibleInvitations.size());

        for (CompanyInvitation invitation : eligibleInvitations) {
            try {
                sendReminderEmail(invitation);
                invitation.setReminderSentAt(LocalDateTime.now());
                invitation.setLastEmailSentAt(LocalDateTime.now());
                invitationRepository.save(invitation);
            } catch (Exception e) {
                log.error("Failed to send reminder email for invitation ID {}", invitation.getId(), e);
            }
        }
    }

    /**
     * Send warning emails for pending invitations expiring in <= 24 hours.
     * Runs every hour.
     */
    @Scheduled(cron = "${hirr.invitations.expiring-warning-cron:0 15 * * * *}")
    @Transactional
    public void processExpiringSoon() {
        int warningHours = invitationProperties.getExpiringWarningHours();
        LocalDateTime threshold = LocalDateTime.now().plusHours(warningHours);

        List<CompanyInvitation> eligibleInvitations = invitationRepository
                .findAllByStatusAndExpiresAtBeforeAndExpiringSoonSentAtIsNull(InvitationStatus.PENDING, threshold);

        if (eligibleInvitations.isEmpty()) {
            return;
        }

        log.info("Found {} pending invitations expiring within {} hours", eligibleInvitations.size(), warningHours);

        for (CompanyInvitation invitation : eligibleInvitations) {
            try {
                sendExpiringSoonEmail(invitation);
                invitation.setExpiringSoonSentAt(LocalDateTime.now());
                invitation.setLastEmailSentAt(LocalDateTime.now());
                invitationRepository.save(invitation);
            } catch (Exception e) {
                log.error("Failed to send expiring soon email for invitation ID {}", invitation.getId(), e);
            }
        }
    }

    /**
     * Auto-expire invitations that have passed their expiration timestamp.
     * Runs every hour.
     */
    @Scheduled(cron = "${hirr.invitations.expiry-check-cron:0 30 * * * *}")
    @Transactional
    public void processExpirations() {
        List<CompanyInvitation> expiredInvitations = invitationRepository
                .findAllByStatusAndExpiresAtBefore(InvitationStatus.PENDING, LocalDateTime.now());

        if (expiredInvitations.isEmpty()) {
            return;
        }

        log.info("Found {} invitations past expiration date. Transitioning to EXPIRED.", expiredInvitations.size());

        for (CompanyInvitation invitation : expiredInvitations) {
            try {
                invitation.setStatus(InvitationStatus.EXPIRED);
                invitation.setLastEmailSentAt(LocalDateTime.now());
                invitationRepository.save(invitation);

                sendExpiredEmail(invitation);
            } catch (Exception e) {
                log.error("Failed to process expiration for invitation ID {}", invitation.getId(), e);
            }
        }
    }

    /**
     * Send resume role activation reminders for profiles idle for >= 24 hours.
     * Runs every hour.
     */
    @Scheduled(cron = "${hirr.role-activation.resume-cron:0 45 * * * *}")
    @Transactional
    public void processRoleActivationResumeReminders() {
        int idleHours = invitationProperties.getRoleActivation().getIdleResumeHours();
        LocalDateTime cutoff = LocalDateTime.now().minusHours(idleHours);

        List<RoleActivationProfile> idleProfiles = roleActivationProfileRepository
                .findAllByStatusAndUpdatedAtBeforeAndResumeEmailSentAtIsNull(ActivationStatus.IN_PROGRESS, cutoff);

        if (idleProfiles.isEmpty()) {
            return;
        }

        log.info("Found {} idle role activation profiles eligible for resume reminder", idleProfiles.size());

        for (RoleActivationProfile profile : idleProfiles) {
            try {
                sendResumeActivationEmail(profile);
                profile.setResumeEmailSentAt(LocalDateTime.now());
                roleActivationProfileRepository.save(profile);
            } catch (Exception e) {
                log.error("Failed to send resume activation email for profile ID {}", profile.getId(), e);
            }
        }
    }

    private void sendReminderEmail(CompanyInvitation invitation) {
        String baseUrl = invitationProperties.getAppBaseUrl();
        String acceptUrl = baseUrl + "/auth/register?invitationToken=" + invitation.getToken();

        Map<String, Object> model = new HashMap<>();
        model.put("recipientName", invitation.getFullName() != null ? invitation.getFullName() : invitation.getEmail());
        model.put("inviterName", invitation.getInvitedBy() != null ? invitation.getInvitedBy().getName() : "HirrApp Administrator");
        model.put("companyName", invitation.getCompany().getName());
        model.put("role", invitation.getRole() != null ? invitation.getRole().getDisplayName() : "MEMBER");
        model.put("department", invitation.getDepartment() != null ? invitation.getDepartment() : "General");
        model.put("acceptUrl", acceptUrl);
        model.put("expiresAt", invitation.getExpiresAt().format(DATE_FORMATTER));

        SendEmailRequest request = SendEmailRequest.builder()
                .recipientEmail(invitation.getEmail())
                .recipientName(invitation.getFullName())
                .emailType(EmailType.INVITATION_REMINDER)
                .templateVariables(model)
                .idempotencyKey("INVITATION_REMINDER:" + invitation.getId())
                .build();

        emailCommunicationService.sendEmail(request);
    }

    private void sendExpiringSoonEmail(CompanyInvitation invitation) {
        String baseUrl = invitationProperties.getAppBaseUrl();
        String acceptUrl = baseUrl + "/auth/register?invitationToken=" + invitation.getToken();

        long hoursRemaining = java.time.Duration.between(LocalDateTime.now(), invitation.getExpiresAt()).toHours();
        if (hoursRemaining < 1) hoursRemaining = 1;

        Map<String, Object> model = new HashMap<>();
        model.put("recipientName", invitation.getFullName() != null ? invitation.getFullName() : invitation.getEmail());
        model.put("inviterName", invitation.getInvitedBy() != null ? invitation.getInvitedBy().getName() : "HirrApp Administrator");
        model.put("companyName", invitation.getCompany().getName());
        model.put("role", invitation.getRole() != null ? invitation.getRole().getDisplayName() : "MEMBER");
        model.put("acceptUrl", acceptUrl);
        model.put("expiresAt", invitation.getExpiresAt().format(DATE_FORMATTER));
        model.put("hoursRemaining", hoursRemaining);

        SendEmailRequest request = SendEmailRequest.builder()
                .recipientEmail(invitation.getEmail())
                .recipientName(invitation.getFullName())
                .emailType(EmailType.INVITATION_EXPIRING_SOON)
                .templateVariables(model)
                .idempotencyKey("INVITATION_EXPIRING_SOON:" + invitation.getId())
                .build();

        emailCommunicationService.sendEmail(request);
    }

    private void sendExpiredEmail(CompanyInvitation invitation) {
        String baseUrl = invitationProperties.getAppBaseUrl();
        String requestNewInvitationUrl = baseUrl + "/auth/invitation-expired?email=" + invitation.getEmail();

        Map<String, Object> model = new HashMap<>();
        model.put("recipientName", invitation.getFullName() != null ? invitation.getFullName() : invitation.getEmail());
        model.put("companyName", invitation.getCompany().getName());
        model.put("role", invitation.getRole() != null ? invitation.getRole().getDisplayName() : "MEMBER");
        model.put("expiredAt", invitation.getExpiresAt().format(DATE_FORMATTER));
        model.put("requestNewUrl", requestNewInvitationUrl);

        SendEmailRequest request = SendEmailRequest.builder()
                .recipientEmail(invitation.getEmail())
                .recipientName(invitation.getFullName())
                .emailType(EmailType.INVITATION_EXPIRED)
                .templateVariables(model)
                .idempotencyKey("INVITATION_EXPIRED:" + invitation.getId())
                .build();

        emailCommunicationService.sendEmail(request);

        // Send in-app notification if user already exists
        userRepository.findByEmail(invitation.getEmail()).ifPresent(user -> {
            try {
                notificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(user.getId())
                        .type(NotificationType.COMPANY_INVITATION)
                        .title("Invitation Expired")
                        .message("Your invitation to join " + invitation.getCompany().getName() + " has expired.")
                        .build());
            } catch (Exception e) {
                log.warn("Could not create in-app notification for expired invitation: {}", e.getMessage());
            }
        });
    }

    private void sendResumeActivationEmail(RoleActivationProfile profile) {
        String baseUrl = invitationProperties.getAppBaseUrl();
        String resumeUrl = baseUrl + "/app/onboarding/activate?profileId=" + profile.getId();

        Map<String, Object> model = new HashMap<>();
        model.put("userName", profile.getUser().getName());
        model.put("companyName", profile.getCompany().getName());
        model.put("role", profile.getTargetRole().getDisplayName());
        model.put("currentStep", profile.getCurrentStep());
        model.put("completionPercentage", profile.getCompletionPercentage());
        model.put("resumeUrl", resumeUrl);

        SendEmailRequest request = SendEmailRequest.builder()
                .userId(profile.getUser().getId())
                .recipientEmail(profile.getUser().getEmail())
                .recipientName(profile.getUser().getName())
                .emailType(EmailType.ROLE_ACTIVATION_RESUME)
                .templateVariables(model)
                .idempotencyKey("ROLE_ACTIVATION_RESUME:" + profile.getId())
                .build();

        emailCommunicationService.sendEmail(request);
    }
}
