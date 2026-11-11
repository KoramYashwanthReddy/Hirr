package com.hyrrapp.modules.referral.notification;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.referral.notification.catalog.ReferralNotificationCatalog;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationCatalogItemResponse;
import com.hyrrapp.modules.referral.notification.dto.ReferralNotificationLogResponse;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Referral Notification Delivery Service Test")
class ReferralNotificationDeliveryServiceTest {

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
                .name("John Referrer")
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
    @DisplayName("Dispatches in-app notification and email when all preferences enabled")
    void shouldDispatchInAppAndEmailWhenEnabled() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-001")
                .eventType(EventType.REFERRAL_SUBMITTED)
                .aggregateId(123L)
                .aggregateType("REFERRAL")
                .userId(100L)
                .tenantId("tenant-a")
                .payload(Map.of("candidateName", "Alice Smith", "jobTitle", "Senior Java Engineer"))
                .build();

        when(logRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.of(defaultPreference));

        NotificationResponse mockNotifResponse = NotificationResponse.builder()
                .id(501L)
                .type(NotificationType.REFERRAL_SUBMITTED)
                .build();
        when(notificationService.createNotification(any(CreateNotificationCommand.class)))
                .thenReturn(mockNotifResponse);

        EmailResponse mockEmailResponse = EmailResponse.builder()
                .id(701L)
                .status(EmailStatus.QUEUED)
                .build();
        when(emailCommunicationService.sendEmail(any(SendEmailRequest.class)))
                .thenReturn(mockEmailResponse);

        deliveryService.dispatchReferralDomainEventNotification(event);

        verify(notificationService).createNotification(any(CreateNotificationCommand.class));
        verify(emailCommunicationService).sendEmail(any(SendEmailRequest.class));

        ArgumentCaptor<ReferralNotificationLogEntity> logCaptor = ArgumentCaptor.forClass(ReferralNotificationLogEntity.class);
        verify(logRepository).save(logCaptor.capture());

        ReferralNotificationLogEntity savedLog = logCaptor.getValue();
        assertThat(savedLog.getEventId()).isEqualTo("evt-001");
        assertThat(savedLog.getNotificationType()).isEqualTo(NotificationType.REFERRAL_SUBMITTED);
        assertThat(savedLog.getRecipientUserId()).isEqualTo(100L);
        assertThat(savedLog.isInAppDelivered()).isTrue();
        assertThat(savedLog.getInAppNotificationId()).isEqualTo(501L);
        assertThat(savedLog.getEmailMessageId()).isEqualTo(701L);
        assertThat(savedLog.getEmailStatus()).isEqualTo("QUEUED");
    }

    @Test
    @DisplayName("Enforces idempotency: suppresses duplicate delivery when log already exists")
    void shouldSuppressDuplicateDelivery() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-dup")
                .eventType(EventType.REFERRAL_QUALIFIED)
                .aggregateId(456L)
                .userId(100L)
                .build();

        ReferralNotificationLogEntity existingLog = ReferralNotificationLogEntity.builder()
                .id(999L)
                .eventId("evt-dup")
                .build();

        when(logRepository.findByIdempotencyKey("ref-notif-log-evt-dup-100"))
                .thenReturn(Optional.of(existingLog));

        deliveryService.dispatchReferralDomainEventNotification(event);

        verify(userRepository, never()).findById(any());
        verify(notificationService, never()).createNotification(any());
        verify(emailCommunicationService, never()).sendEmail(any());
        verify(logRepository, never()).save(any());
    }

    @Test
    @DisplayName("Suppresses email dispatch when user disabled email notifications")
    void shouldSuppressEmailWhenEmailDisabled() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-002")
                .eventType(EventType.REFERRAL_CREDIT_AWARD_ISSUED)
                .aggregateId(789L)
                .userId(100L)
                .payload(Map.of("credits", "500", "milestone", "INTERVIEW_PASSED"))
                .build();

        NotificationPreference emailDisabledPref = NotificationPreference.builder()
                .user(testUser)
                .enabled(true)
                .creditRewardNotificationsEnabled(true)
                .inAppNotificationsEnabled(true)
                .emailNotificationsEnabled(false) // email explicitly off
                .build();

        when(logRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.of(emailDisabledPref));

        NotificationResponse mockNotifResponse = NotificationResponse.builder()
                .id(502L)
                .type(NotificationType.REFERRAL_CREDIT_AWARD_ISSUED)
                .build();
        when(notificationService.createNotification(any())).thenReturn(mockNotifResponse);

        deliveryService.dispatchReferralDomainEventNotification(event);

        verify(notificationService).createNotification(any());
        verify(emailCommunicationService, never()).sendEmail(any());

        ArgumentCaptor<ReferralNotificationLogEntity> logCaptor = ArgumentCaptor.forClass(ReferralNotificationLogEntity.class);
        verify(logRepository).save(logCaptor.capture());

        ReferralNotificationLogEntity savedLog = logCaptor.getValue();
        assertThat(savedLog.isInAppDelivered()).isTrue();
        assertThat(savedLog.getEmailStatus()).isEqualTo("SUPPRESSED");
        assertThat(savedLog.getEmailMessageId()).isNull();
    }

    @Test
    @DisplayName("Suppresses both in-app and email when user disabled credit reward category")
    void shouldSuppressAllWhenCategoryDisabled() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-003")
                .eventType(EventType.REFERRAL_CREDIT_AWARD_MATURED)
                .userId(100L)
                .payload(Map.of("credits", "1000"))
                .build();

        NotificationPreference categoryDisabledPref = NotificationPreference.builder()
                .user(testUser)
                .enabled(true)
                .creditRewardNotificationsEnabled(false) // category off
                .inAppNotificationsEnabled(true)
                .emailNotificationsEnabled(true)
                .build();

        when(logRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.of(categoryDisabledPref));

        deliveryService.dispatchReferralDomainEventNotification(event);

        verify(notificationService, never()).createNotification(any());
        verify(emailCommunicationService, never()).sendEmail(any());

        ArgumentCaptor<ReferralNotificationLogEntity> logCaptor = ArgumentCaptor.forClass(ReferralNotificationLogEntity.class);
        verify(logRepository).save(logCaptor.capture());

        ReferralNotificationLogEntity savedLog = logCaptor.getValue();
        assertThat(savedLog.isInAppDelivered()).isFalse();
        assertThat(savedLog.getEmailStatus()).isEqualTo("SUPPRESSED");
    }

    @Test
    @DisplayName("Resolves recipient from payload referrerUserId when event userId is absent")
    void shouldResolveRecipientFromPayloadReferrerUserId() {
        DomainEvent event = DomainEvent.builder()
                .eventId("evt-004")
                .eventType(EventType.REFERRAL_SUBMITTED)
                .userId(null) // null at event root
                .payload(Map.of("referrerUserId", 100L, "candidateName", "Bob"))
                .build();

        when(logRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(userRepository.findById(100L)).thenReturn(Optional.of(testUser));
        when(preferenceRepository.findByUserId(100L)).thenReturn(Optional.of(defaultPreference));

        deliveryService.dispatchReferralDomainEventNotification(event);

        verify(userRepository).findById(100L);
        verify(notificationService).createNotification(any());
    }

    @Test
    @DisplayName("User referral notification operations: list, unread count, mark read, mark all read")
    void shouldHandleUserNotificationQueriesAndUpdates() {
        Pageable pageable = PageRequest.of(0, 10);
        Notification notif = Notification.builder()
                .id(10L)
                .user(testUser)
                .type(NotificationType.REFERRAL_SUBMITTED)
                .status(NotificationStatus.UNREAD)
                .title("Referral Submitted")
                .message("Test message")
                .build();

        when(notificationRepository.findReferralNotifications(eq(100L), any(), any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(notif)));
        when(notificationRepository.countUnreadReferralNotifications(eq(100L), any(), any()))
                .thenReturn(1L);
        when(notificationRepository.findByIdAndUserId(10L, 100L))
                .thenReturn(Optional.of(notif));
        when(notificationRepository.save(any(Notification.class)))
                .thenReturn(notif);
        when(notificationRepository.markAllReferralAsReadByUserId(eq(100L), any(), any(), any()))
                .thenReturn(5);

        Page<NotificationResponse> page = deliveryService.getUserReferralNotifications(100L, pageable);
        assertThat(page.getContent()).hasSize(1);

        long unreadCount = deliveryService.getUnreadReferralNotificationCount(100L);
        assertThat(unreadCount).isEqualTo(1L);

        NotificationResponse marked = deliveryService.markReferralNotificationAsRead(10L, 100L);
        assertThat(marked).isNotNull();

        int allMarked = deliveryService.markAllReferralNotificationsAsRead(100L);
        assertThat(allMarked).isEqualTo(5);
    }

    @Test
    @DisplayName("Catalog and diagnostic logs retrieval return expected data")
    void shouldReturnCatalogAndSearchLogs() {
        List<ReferralNotificationCatalogItemResponse> catalog = deliveryService.getCatalogItems();
        assertThat(catalog).hasSize(11);

        ReferralNotificationLogEntity logEntity = ReferralNotificationLogEntity.builder()
                .id(1L)
                .eventId("evt-test")
                .notificationType(NotificationType.REFERRAL_SUBMITTED)
                .recipientUserId(100L)
                .build();

        when(logRepository.searchLogs(eq("tenant-1"), eq("evt-test"), eq(NotificationType.REFERRAL_SUBMITTED), any()))
                .thenReturn(new PageImpl<>(List.of(logEntity)));

        Page<ReferralNotificationLogResponse> logs = deliveryService.searchDeliveryLogs(
                "tenant-1", "evt-test", NotificationType.REFERRAL_SUBMITTED, PageRequest.of(0, 10));

        assertThat(logs.getContent()).hasSize(1);
        assertThat(logs.getContent().get(0).getEventId()).isEqualTo("evt-test");
    }
}

