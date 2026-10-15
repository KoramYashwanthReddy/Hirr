package com.hyrrapp.modules.notification.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.persistence.PostgresIdempotentInsert;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationPreferenceResponse;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.dto.UnreadNotificationCountResponse;
import com.hyrrapp.modules.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.notification.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationPreferenceRepository notificationPreferenceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailCommunicationService emailCommunicationService;

    @Mock
    private PostgresIdempotentInsert idempotentInsert;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .name("Alice Smith")
                .firstName("Alice")
                .lastName("Smith")
                .email("alice@example.com")
                .role(Role.USER)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("getNotifications: should return paginated notifications for user")
    void testGetNotifications() {
        Pageable pageable = PageRequest.of(0, 10);
        Notification notification = Notification.builder()
                .id(10L)
                .user(testUser)
                .type(NotificationType.GENERAL)
                .title("Test")
                .message("Test message")
                .status(NotificationStatus.UNREAD)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationRepository.findByUserId(1L, pageable)).thenReturn(new PageImpl<>(List.of(notification), pageable, 1));

        PageResponse<NotificationResponse> response = notificationService.getNotifications("alice@example.com", pageable);

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getTitle()).isEqualTo("Test");
        assertThat(response.getTotalElements()).isEqualTo(1L);
    }

    @Test
    @DisplayName("getUnreadNotifications: should return unread notifications")
    void testGetUnreadNotifications() {
        Pageable pageable = PageRequest.of(0, 10);
        Notification notification = Notification.builder()
                .id(11L)
                .user(testUser)
                .type(NotificationType.APPLICATION_CREATED)
                .title("App Created")
                .message("Created")
                .status(NotificationStatus.UNREAD)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationRepository.findByUserIdAndStatus(1L, NotificationStatus.UNREAD, pageable))
                .thenReturn(new PageImpl<>(List.of(notification), pageable, 1));

        PageResponse<NotificationResponse> response = notificationService.getUnreadNotifications("alice@example.com", pageable);

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getStatus()).isEqualTo(NotificationStatus.UNREAD);
    }

    @Test
    @DisplayName("getUnreadCount: should return unread count")
    void testGetUnreadCount() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationRepository.countByUserIdAndStatus(1L, NotificationStatus.UNREAD)).thenReturn(5L);

        UnreadNotificationCountResponse response = notificationService.getUnreadCount("alice@example.com");

        assertThat(response.getCount()).isEqualTo(5L);
    }

    @Test
    @DisplayName("getNotificationById: should return notification when owned by user")
    void testGetNotificationByIdSuccess() {
        Notification notification = Notification.builder()
                .id(12L)
                .user(testUser)
                .type(NotificationType.INTERVIEW_CREATED)
                .title("Interview")
                .message("Interview Scheduled")
                .status(NotificationStatus.UNREAD)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationRepository.findByIdAndUserId(12L, 1L)).thenReturn(Optional.of(notification));

        NotificationResponse response = notificationService.getNotificationById(12L, "alice@example.com");

        assertThat(response.getId()).isEqualTo(12L);
        assertThat(response.getTitle()).isEqualTo("Interview");
    }

    @Test
    @DisplayName("getNotificationById: should throw ResourceNotFoundException when not found")
    void testGetNotificationByIdNotFound() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationRepository.findByIdAndUserId(99L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.getNotificationById(99L, "alice@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("notification reads: reject a missing authenticated identity without selecting another user")
    void testMissingIdentityFailsClosed() {
        assertThatThrownBy(() -> notificationService.getNotifications(" ", PageRequest.of(0, 10)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("markAsRead: should mark unread notification as READ and set readAt")
    void testMarkAsRead() {
        Notification notification = Notification.builder()
                .id(13L)
                .user(testUser)
                .type(NotificationType.GENERAL)
                .title("General")
                .message("Hello")
                .status(NotificationStatus.UNREAD)
                .createdAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationRepository.findByIdAndUserId(13L, 1L)).thenReturn(Optional.of(notification));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationResponse response = notificationService.markAsRead(13L, "alice@example.com");

        assertThat(response.getStatus()).isEqualTo(NotificationStatus.READ);
        assertThat(response.getReadAt()).isNotNull();
    }

    @Test
    @DisplayName("markAsRead: should be idempotent when already READ")
    void testMarkAsReadIdempotent() {
        LocalDateTime readAt = LocalDateTime.now().minusHours(1);
        Notification notification = Notification.builder()
                .id(14L)
                .user(testUser)
                .type(NotificationType.GENERAL)
                .title("General")
                .message("Hello")
                .status(NotificationStatus.READ)
                .readAt(readAt)
                .createdAt(LocalDateTime.now().minusDays(1))
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationRepository.findByIdAndUserId(14L, 1L)).thenReturn(Optional.of(notification));

        NotificationResponse response = notificationService.markAsRead(14L, "alice@example.com");

        assertThat(response.getStatus()).isEqualTo(NotificationStatus.READ);
        assertThat(response.getReadAt()).isEqualTo(readAt);
        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("markAllAsRead: should update all unread notifications")
    void testMarkAllAsRead() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationRepository.markAllAsReadByUserId(eq(1L), any(LocalDateTime.class))).thenReturn(4);

        int updated = notificationService.markAllAsRead("alice@example.com");

        assertThat(updated).isEqualTo(4);
    }

    @Test
    @DisplayName("deleteNotification: should delete notification")
    void testDeleteNotification() {
        Notification notification = Notification.builder()
                .id(15L)
                .user(testUser)
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationRepository.findByIdAndUserId(15L, 1L)).thenReturn(Optional.of(notification));

        notificationService.deleteNotification(15L, "alice@example.com");

        verify(notificationRepository).delete(notification);
    }

    @Test
    @DisplayName("createNotification: should create and save notification when preferences allow")
    void testCreateNotificationSuccess() {
        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(1L)
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .title("Status Changed")
                .message("Moved to OFFER")
                .relatedResourceType(RelatedResourceType.APPLICATION)
                .relatedResourceId(20L)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty()); // default enabled
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(100L);
            n.setCreatedAt(LocalDateTime.now());
            return n;
        });

        NotificationResponse response = notificationService.createNotification(command);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getTitle()).isEqualTo("Status Changed");
        assertThat(response.getStatus()).isEqualTo(NotificationStatus.UNREAD);
    }

    @Test
    @DisplayName("createNotification: returns the original record for a repeated logical event")
    void testCreateNotificationIdempotency() {
        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(1L)
                .type(NotificationType.COMPANY_APPROVED)
                .title("Company approved")
                .message("The verification case is complete.")
                .idempotencyKey("verification:approved:case:77")
                .build();
        Notification existing = Notification.builder()
                .id(101L).user(testUser).type(NotificationType.COMPANY_APPROVED)
                .title("Company approved").message("The verification case is complete.")
                .status(NotificationStatus.UNREAD).idempotencyKey(command.getIdempotencyKey())
                .createdAt(LocalDateTime.now()).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationRepository.findByIdempotencyKey(command.getIdempotencyKey())).thenReturn(Optional.of(existing));

        NotificationResponse response = notificationService.createNotification(command);

        assertThat(response.getId()).isEqualTo(101L);
        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("createNotification: PostgreSQL conflict returns the committed winner without retrying the insert")
    void testCreateNotificationConcurrentConflictReturnsWinner() {
        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(1L).type(NotificationType.COMPANY_APPROVED).title("Approved")
                .message("The case is complete.").idempotencyKey("tenant:9:event:77:user:1").build();
        Notification winner = Notification.builder().id(201L).user(testUser)
                .type(NotificationType.COMPANY_APPROVED).title("Approved").message("The case is complete.")
                .status(NotificationStatus.UNREAD).idempotencyKey(command.getIdempotencyKey())
                .createdAt(LocalDateTime.now()).build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationRepository.findByIdempotencyKey(command.getIdempotencyKey()))
                .thenReturn(Optional.empty(), Optional.of(winner));
        when(idempotentInsert.notification(any())).thenReturn(
                new PostgresIdempotentInsert.InsertResult(true, java.util.OptionalLong.empty()));

        NotificationResponse result = notificationService.createNotification(command);

        assertThat(result.getId()).isEqualTo(201L);
        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(emailCommunicationService);
    }

    @Test
    @DisplayName("createNotification: unrelated PostgreSQL persistence failures are propagated")
    void testCreateNotificationDoesNotSwallowPersistenceFailure() {
        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(1L).type(NotificationType.GENERAL).title("Title").message("Message")
                .idempotencyKey("tenant:9:event:77:user:1").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(idempotentInsert.notification(any())).thenThrow(new IllegalStateException("database unavailable"));

        assertThatThrownBy(() -> notificationService.createNotification(command))
                .isInstanceOf(IllegalStateException.class).hasMessage("database unavailable");
    }

    @Test
    @DisplayName("createNotification: should skip creation when globally disabled")
    void testCreateNotificationGloballyDisabled() {
        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(1L)
                .type(NotificationType.GENERAL)
                .title("General")
                .message("Message")
                .build();

        NotificationPreference pref = NotificationPreference.builder()
                .enabled(false)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(pref));

        NotificationResponse response = notificationService.createNotification(command);

        assertThat(response).isNull();
        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("createNotification: should skip creation when category is disabled")
    void testCreateNotificationCategoryDisabled() {
        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(1L)
                .type(NotificationType.INTERVIEW_REMINDER)
                .title("Reminder")
                .message("Interview in 1 hour")
                .build();

        NotificationPreference pref = NotificationPreference.builder()
                .enabled(true)
                .interviewReminderNotificationsEnabled(false)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(pref));

        NotificationResponse response = notificationService.createNotification(command);

        assertThat(response).isNull();
        verify(notificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("updatePreferences: should create or update user preferences")
    void testUpdatePreferences() {
        UpdateNotificationPreferenceRequest request = UpdateNotificationPreferenceRequest.builder()
                .enabled(true)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(false)
                .interviewNotificationsEnabled(true)
                .interviewReminderNotificationsEnabled(false)
                .generalNotificationsEnabled(true)
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(notificationPreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(notificationPreferenceRepository.save(any(NotificationPreference.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        NotificationPreferenceResponse response = notificationService.updatePreferences("alice@example.com", request);

        assertThat(response.isEnabled()).isTrue();
        assertThat(response.isApplicationStatusNotificationsEnabled()).isFalse();
        assertThat(response.isInterviewReminderNotificationsEnabled()).isFalse();
    }
}
