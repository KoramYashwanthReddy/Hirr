package com.hyrrapp.modules.referral.notification;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.referral.notification.entity.ReferralNotificationLogEntity;
import com.hyrrapp.modules.referral.notification.repository.ReferralNotificationLogRepository;
import com.hyrrapp.modules.referral.notification.service.impl.ReferralNotificationDeliveryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Referral Notification Privacy, Idempotency & Channel Separation Tests")
class ReferralNotificationPrivacyAndIdempotencyTest {

    @Mock
    private ReferralNotificationLogRepository logRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationPreferenceRepository preferenceRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private EmailCommunicationService emailCommunicationService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReferralNotificationDeliveryServiceImpl deliveryService;

    private User testUser;
    private NotificationPreference defaultPreference;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(100L)
                .email("referrer@example.com")
                .name("Alice Referrer")
                .build();

        defaultPreference = NotificationPreference.builder()
                .id(1L)
                .user(testUser)
                .enabled(true)
                .referralNotificationsEnabled(true)
                .creditRewardNotificationsEnabled(true)
                .inAppNotificationsEnabled(true)
                .emailNotificationsEnabled(true)
                .build();
    }

    @Test
    @DisplayName("Privacy Safeguard: Private interview notes, rejection reasons and salary details are never leaked to referrers")
    void shouldNeverLeakCandidatePrivateNotesOrSalariesToReferrer() {
        Map<String, Object> payloadWithSensitiveData = new HashMap<>();
        payloadWithSensitiveData.put("candidateName", "Jane Doe");
        payloadWithSensitiveData.put("jobTitle", "Tech Lead");
        payloadWithSensitiveData.put("milestone", "INTERVIEW_STAGE");
        // Sensitive recruiter / interviewer fields that must NEVER appear in referrer communications:
        payloadWithSensitiveData.put("interviewerNotes", "Failed system design on sharding strategy");
        payloadWithSensitiveData.put("interviewScore", 2);
        payloadWithSensitiveData.put("rejectionReason", "Poor culture fit & inadequate communication");
        payloadWithSensitiveData.put("offeredSalary", "$250,000 USD");
        payloadWithSensitiveData.put("otherUserBalance", "950,000 Hirr Credits");

        DomainEvent event = DomainEvent.builder()
                .eventId("evt-priv-001")
                .eventType(EventType.REFERRAL_COMPLETED)
                .aggregateId(777L)
                .userId(100L)
                .payload(payloadWithSensitiveData)
                .build();

        when(logRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.of(defaultPreference));

        NotificationResponse mockNotif = NotificationResponse.builder()
                .id(901L)
                .type(NotificationType.REFERRAL_COMPLETED)
                .build();
        when(notificationService.createNotification(any())).thenReturn(mockNotif);

        deliveryService.dispatchReferralDomainEventNotification(event);

        // Verify In-App Notification message content
        ArgumentCaptor<CreateNotificationCommand> notifCaptor = ArgumentCaptor.forClass(CreateNotificationCommand.class);
        verify(notificationService).createNotification(notifCaptor.capture());
        CreateNotificationCommand command = notifCaptor.getValue();

        assertThat(command.getMessage()).doesNotContain("Failed system design");
        assertThat(command.getMessage()).doesNotContain("Poor culture fit");
        assertThat(command.getMessage()).doesNotContain("$250,000");
        assertThat(command.getMessage()).doesNotContain("950,000");
        assertThat(command.getMessage()).contains("Jane Doe");

        // Verify Email message content
        ArgumentCaptor<SendEmailRequest> emailCaptor = ArgumentCaptor.forClass(SendEmailRequest.class);
        verify(emailCommunicationService).sendEmail(emailCaptor.capture());
        SendEmailRequest emailReq = emailCaptor.getValue();

        String emailMsg = (String) emailReq.getTemplateVariables().get("message");
        assertThat(emailMsg).doesNotContain("Failed system design");
        assertThat(emailMsg).doesNotContain("Poor culture fit");
        assertThat(emailMsg).doesNotContain("$250,000");
        assertThat(emailMsg).doesNotContain("950,000");
        assertThat(emailMsg).contains("Jane Doe");
    }

    @Test
    @DisplayName("Channel Separation: Email delivery failure does not prevent in-app notification logging")
    void shouldRecordChannelOutcomesIndependentlyWhenEmailFails() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-chan-001")
                .eventType(EventType.REFERRAL_QUALIFIED)
                .aggregateId(888L)
                .userId(100L)
                .tenantId("tenant-finance")
                .payload(Map.of("candidateName", "Charlie Brown", "jobTitle", "DevOps Engineer"))
                .build();

        when(logRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.of(defaultPreference));

        NotificationResponse mockNotif = NotificationResponse.builder()
                .id(902L)
                .type(NotificationType.REFERRAL_QUALIFIED)
                .build();
        when(notificationService.createNotification(any())).thenReturn(mockNotif);

        // Simulate email failure (e.g. SMTP timeout / provider exception)
        when(emailCommunicationService.sendEmail(any())).thenThrow(new RuntimeException("SMTP connection timed out"));

        deliveryService.dispatchReferralDomainEventNotification(event);

        ArgumentCaptor<ReferralNotificationLogEntity> logCaptor = ArgumentCaptor.forClass(ReferralNotificationLogEntity.class);
        verify(logRepository).save(logCaptor.capture());

        ReferralNotificationLogEntity savedLog = logCaptor.getValue();
        // In-app was successfully created:
        assertThat(savedLog.isInAppDelivered()).isTrue();
        assertThat(savedLog.getInAppNotificationId()).isEqualTo(902L);
        // Email failure was safely isolated and tracked:
        assertThat(savedLog.getEmailStatus()).isEqualTo("FAILED");
        assertThat(savedLog.getEmailMessageId()).isNull();
        assertThat(savedLog.getTenantId()).isEqualTo("tenant-finance");
    }

    @Test
    @DisplayName("Idempotency Safeguard: Exact same event cannot create duplicate delivery records")
    void shouldPreventDuplicateDeliveryOnReplay() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-replay-999")
                .eventType(EventType.REFERRAL_CREDIT_AWARD_ISSUED)
                .aggregateId(999L)
                .userId(100L)
                .payload(Map.of("credits", "250", "milestone", "HIRED"))
                .build();

        // First pass: not present
        when(logRepository.findByIdempotencyKey("ref-notif-log-evt-replay-999-100"))
                .thenReturn(Optional.empty());
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.of(defaultPreference));

        deliveryService.dispatchReferralDomainEventNotification(event);

        verify(logRepository, times(1)).save(any(ReferralNotificationLogEntity.class));

        // Second pass: present
        when(logRepository.findByIdempotencyKey("ref-notif-log-evt-replay-999-100"))
                .thenReturn(Optional.of(ReferralNotificationLogEntity.builder().id(1234L).build()));

        deliveryService.dispatchReferralDomainEventNotification(event);

        // Verify save was NOT called a second time
        verify(logRepository, times(1)).save(any(ReferralNotificationLogEntity.class));
    }
}

