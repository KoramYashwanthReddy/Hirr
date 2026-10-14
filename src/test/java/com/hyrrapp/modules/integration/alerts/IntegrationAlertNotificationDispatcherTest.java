package com.hyrrapp.modules.integration.alerts;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertIncident;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertNotificationLog;
import com.hyrrapp.modules.integration.alerts.entity.IntegrationAlertRule;
import com.hyrrapp.modules.integration.alerts.model.AlertNotificationStatus;
import com.hyrrapp.modules.integration.alerts.model.NotificationChannel;
import com.hyrrapp.modules.integration.alerts.repository.IntegrationAlertNotificationLogRepository;
import com.hyrrapp.modules.integration.alerts.service.impl.IntegrationAlertNotificationDispatcher;
import com.hyrrapp.modules.integration.health.model.AlertSeverity;
import com.hyrrapp.modules.integration.health.model.AlertStatus;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IntegrationAlertNotificationDispatcherTest {

    @Mock private NotificationService notificationService;
    @Mock private IntegrationAlertNotificationLogRepository notificationLogRepository;
    @Mock private UserRepository userRepository;
    @Mock private EmailCommunicationService emailService;

    @InjectMocks
    private IntegrationAlertNotificationDispatcher dispatcher;

    private IntegrationAlertIncident incident;
    private IntegrationAlertRule rule;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(dispatcher, "emailService", emailService);

        incident = IntegrationAlertIncident.builder()
                .id(1L)
                .userId(100L)
                .title("High Failure Rate")
                .summary("50% of webhooks failing")
                .severity(AlertSeverity.ERROR)
                .status(AlertStatus.ACTIVE)
                .fingerprint("FP-1")
                .componentType("WEBHOOK")
                .componentName("Zapier")
                .build();

        rule = IntegrationAlertRule.builder()
                .id(10L)
                .cooldownMinutes(15)
                .notificationChannel(NotificationChannel.IN_APP)
                .build();
    }

    @Test
    @DisplayName("Dispatches in-app notification and logs SENT")
    void dispatchesInAppNotification() {
        dispatcher.dispatch(incident, rule);

        verify(notificationService).createNotification(any(CreateNotificationCommand.class));

        ArgumentCaptor<IntegrationAlertNotificationLog> captor = ArgumentCaptor.forClass(IntegrationAlertNotificationLog.class);
        verify(notificationLogRepository).save(captor.capture());

        assertThat(captor.getValue().getStatus()).isEqualTo(AlertNotificationStatus.SENT);
        assertThat(captor.getValue().getChannel()).isEqualTo(NotificationChannel.IN_APP);
        assertThat(incident.getLastNotifiedAt()).isNotNull();
    }

    @Test
    @DisplayName("Suppresses notification when cooldown has not elapsed")
    void suppressesDuringCooldown() {
        // Last notified 5 minutes ago (cooldown is 15 minutes)
        incident.setLastNotifiedAt(LocalDateTime.now().minusMinutes(5));

        dispatcher.dispatch(incident, rule);

        // In-app service should not be called again
        verify(notificationService, never()).createNotification(any());

        ArgumentCaptor<IntegrationAlertNotificationLog> captor = ArgumentCaptor.forClass(IntegrationAlertNotificationLog.class);
        verify(notificationLogRepository).save(captor.capture());

        assertThat(captor.getValue().getStatus()).isEqualTo(AlertNotificationStatus.SUPPRESSED_COOLDOWN);
    }

    @Test
    @DisplayName("Dispatches email notification when channel is EMAIL")
    void dispatchesEmailNotification() {
        rule.setNotificationChannel(NotificationChannel.EMAIL);
        User user = new User();
        user.setId(100L);
        user.setEmail("admin@hyrrapp.com");

        when(userRepository.findById(100L)).thenReturn(Optional.of(user));

        dispatcher.dispatch(incident, rule);

        verify(emailService).sendEmail(any(SendEmailRequest.class));

        ArgumentCaptor<IntegrationAlertNotificationLog> captor = ArgumentCaptor.forClass(IntegrationAlertNotificationLog.class);
        verify(notificationLogRepository).save(captor.capture());

        assertThat(captor.getValue().getStatus()).isEqualTo(AlertNotificationStatus.SENT);
        assertThat(captor.getValue().getChannel()).isEqualTo(NotificationChannel.EMAIL);
    }

    @Test
    @DisplayName("Catches notification service failure and logs FAILED safely")
    void catchesNotificationFailureSafely() {
        when(notificationService.createNotification(any())).thenThrow(new RuntimeException("Notification service down"));

        dispatcher.dispatch(incident, rule);

        ArgumentCaptor<IntegrationAlertNotificationLog> captor = ArgumentCaptor.forClass(IntegrationAlertNotificationLog.class);
        verify(notificationLogRepository).save(captor.capture());

        assertThat(captor.getValue().getStatus()).isEqualTo(AlertNotificationStatus.FAILED);
        assertThat(captor.getValue().getErrorMessage()).contains("Notification service down");
    }
}
