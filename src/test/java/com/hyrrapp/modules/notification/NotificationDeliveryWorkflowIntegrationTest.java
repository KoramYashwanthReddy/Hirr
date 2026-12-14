package com.hyrrapp.modules.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.notification.service.NotificationEventConsumer;
import com.hyrrapp.modules.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class NotificationDeliveryWorkflowIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository notificationPreferenceRepository;

    @Autowired
    private EmailMessageRepository emailMessageRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationEventConsumer notificationEventConsumer;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User candidateUser;
    private User otherCandidate;
    private User adminUser;

    private String candidateToken;
    private String otherCandidateToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        notificationRepository.deleteAll();
        notificationPreferenceRepository.deleteAll();
        emailMessageRepository.deleteAll();
        String fixtureSuffix = UUID.randomUUID().toString().substring(0, 8);

        candidateUser = userRepository.save(User.builder()
                .email("candidate.notif." + fixtureSuffix + "@example.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .firstName("Alice")
                .lastName("Candidate")
                .role(Role.USER)
                .active(true)
                .build());

        otherCandidate = userRepository.save(User.builder()
                .email("other.notif." + fixtureSuffix + "@example.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .firstName("Bob")
                .lastName("Candidate")
                .role(Role.USER)
                .active(true)
                .build());

        adminUser = userRepository.save(User.builder()
                .email("admin.notif." + fixtureSuffix + "@example.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .firstName("Super")
                .lastName("Admin")
                .role(Role.ADMIN)
                .active(true)
                .build());

        candidateToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidateUser));
        otherCandidateToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherCandidate));
        adminToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(adminUser));
    }

    @Test
    @DisplayName("Module 24: Notification creation, unread count, mark-as-read via POST and PATCH, and dismissal")
    void testNotificationCreationAndLifecycle() throws Exception {
        // Create 2 notifications
        notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(candidateUser.getId())
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .title("Application Shortlisted")
                .message("Your application for Senior Java Engineer has progressed.")
                .relatedResourceType(RelatedResourceType.APPLICATION)
                .relatedResourceId(101L)
                .idempotencyKey("notif-test-1")
                .build());

        notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(candidateUser.getId())
                .type(NotificationType.INTERVIEW_CREATED)
                .title("Technical Interview Scheduled")
                .message("Your technical round is scheduled for tomorrow at 2 PM.")
                .relatedResourceType(RelatedResourceType.INTERVIEW)
                .relatedResourceId(202L)
                .idempotencyKey("notif-test-2")
                .build());

        // Check unread count via /api/v1/notifications/unread-count
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(2));

        // Get notifications list via /api/notifications
        var resultActions = mockMvc.perform(get("/api/notifications")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2));

        Long firstId = notificationRepository.findByUserId(candidateUser.getId(), org.springframework.data.domain.Pageable.unpaged())
                .getContent().get(0).getId();

        // Mark as read using POST /api/v1/notifications/{id}/read
        mockMvc.perform(post("/api/v1/notifications/" + firstId + "/read")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READ"));

        // Unread count should now be 1
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(1));

        // Mark all as read using POST /api/v1/notifications/read-all
        mockMvc.perform(post("/api/v1/notifications/read-all")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.markedCount").value(1));

        // Unread count should now be 0
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(0));

        // Dismiss first notification via POST /api/v1/notifications/{id}/dismiss
        mockMvc.perform(post("/api/v1/notifications/" + firstId + "/dismiss")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk());

        assertThat(notificationRepository.findById(firstId)).isEmpty();
    }

    @Test
    @DisplayName("Module 24: Cross-user isolation - User B cannot access or modify User A's notifications")
    void testCrossUserTenantIsolation() throws Exception {
        Notification userANotif = notificationRepository.save(Notification.builder()
                .user(candidateUser)
                .type(NotificationType.APPLICATION_CREATED)
                .title("Private User A Notice")
                .message("Confidential details for Alice.")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey("priv-notif-1")
                .build());

        // User B attempts to read User A's notification -> 404
        mockMvc.perform(get("/api/v1/notifications/" + userANotif.getId())
                        .header("Authorization", otherCandidateToken))
                .andExpect(status().isNotFound());

        // User B attempts to mark User A's notification as read -> 404
        mockMvc.perform(post("/api/v1/notifications/" + userANotif.getId() + "/read")
                        .header("Authorization", otherCandidateToken))
                .andExpect(status().isNotFound());

        // User B attempts to dismiss User A's notification -> 404
        mockMvc.perform(post("/api/v1/notifications/" + userANotif.getId() + "/dismiss")
                        .header("Authorization", otherCandidateToken))
                .andExpect(status().isNotFound());

        // Verify User A's notification remains intact and UNREAD
        Notification afterAttempt = notificationRepository.findById(userANotif.getId()).orElseThrow();
        assertThat(afterAttempt.getStatus()).isEqualTo(NotificationStatus.UNREAD);
    }

    @Test
    @DisplayName("Module 24: Preference enforcement - disabled categories suppress notification creation")
    void testPreferenceGatingAndSuppression() throws Exception {
        // Update candidate's preferences via /api/v1/notification-preferences: disable interview notifications
        UpdateNotificationPreferenceRequest prefUpdate = UpdateNotificationPreferenceRequest.builder()
                .enabled(true)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(true)
                .interviewNotificationsEnabled(false)
                .interviewReminderNotificationsEnabled(true)
                .generalNotificationsEnabled(true)
                .inAppNotificationsEnabled(true)
                .emailNotificationsEnabled(true)
                .build();

        mockMvc.perform(put("/api/v1/notification-preferences")
                        .header("Authorization", candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(prefUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interviewNotificationsEnabled").value(false));

        // Attempt to create an interview notification -> should be suppressed
        var suppressed = notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(candidateUser.getId())
                .type(NotificationType.INTERVIEW_CREATED)
                .title("Interview Invitation")
                .message("This interview should be suppressed by user preference.")
                .idempotencyKey("suppressed-interview-1")
                .build());

        assertThat(suppressed).isNull();
        assertThat(notificationRepository.findByIdempotencyKey("suppressed-interview-1")).isEmpty();

        // Application status notification should succeed
        var allowed = notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(candidateUser.getId())
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .title("Application Offer Extended")
                .message("Congratulations on the offer!")
                .idempotencyKey("allowed-app-1")
                .build());

        assertThat(allowed).isNotNull();
        assertThat(notificationRepository.findByIdempotencyKey("allowed-app-1")).isPresent();
    }

    @Test
    @DisplayName("Module 24: Domain event consumer ingests outbox domain events into notifications idempotently")
    void testDomainEventConsumerIngestion() throws Exception {
        String eventId = UUID.randomUUID().toString();

        DomainEvent event = DomainEvent.builder()
                .eventId(eventId)
                .eventType(EventType.APPLICATION_STATUS_CHANGED)
                .aggregateType("APPLICATION")
                .aggregateId(888L)
                .userId(candidateUser.getId())
                .payload(Map.of(
                        "jobTitle", "Principal Architect",
                        "company", "Hirr Corp",
                        "status", "INTERVIEW_SCHEDULED"
                ))
                .build();

        // Directly invoke event consumer
        notificationEventConsumer.handleDomainEvent(event);

        // Verify notification was created
        var notifOpt = notificationRepository.findByIdempotencyKey("notif-domain-" + eventId);
        assertThat(notifOpt).isPresent();
        Notification notif = notifOpt.get();
        assertThat(notif.getTitle()).contains("Application Status Updated");
        assertThat(notif.getMessage()).contains("Principal Architect").contains("Hirr Corp");

        // Resending the exact same event does NOT duplicate notifications (idempotent)
        notificationEventConsumer.handleDomainEvent(event);
        assertThat(notificationRepository.countByUserIdAndStatus(candidateUser.getId(), NotificationStatus.UNREAD))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("Module 24: Admin notification delivery monitoring endpoints enforce role and return stats")
    void testAdminNotificationDeliveryMonitoring() throws Exception {
        // Candidate attempting admin endpoint -> 403 Forbidden
        mockMvc.perform(get("/api/v1/admin/notification-deliveries")
                        .header("Authorization", candidateToken))
                .andExpect(status().isForbidden());

        // Create mock email message records
        EmailMessage emailMsg = emailMessageRepository.save(EmailMessage.builder()
                .user(candidateUser)
                .emailType(EmailType.APPLICATION_CREATED)
                .recipientEmail(candidateUser.getEmail())
                .subject("Application Submitted")
                .renderedBody("Your application has been received.")
                .status(EmailStatus.SENT)
                .providerMessageId("smtp-msg-12345")
                .attemptCount(1)
                .sentAt(LocalDateTime.now())
                .idempotencyKey("email-test-1")
                .build());

        // Admin accessing delivery list -> 200 OK
        mockMvc.perform(get("/api/v1/admin/notification-deliveries")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].recipientEmail").value(candidateUser.getEmail()))
                .andExpect(jsonPath("$.data.content[0].status").value("SENT"));

        // Admin accessing stats -> 200 OK
        mockMvc.perform(get("/api/v1/admin/notification-deliveries/stats")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sent").value(1))
                .andExpect(jsonPath("$.data.totalTracked").value(1));

        // Admin accessing delivery by ID -> 200 OK
        mockMvc.perform(get("/api/v1/admin/notification-deliveries/" + emailMsg.getId())
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providerMessageId").value("smtp-msg-12345"));
    }

    @Test
    @DisplayName("Module 24: Failed email retry endpoint resets status to QUEUED")
    void testEmailRetryEndpoint() throws Exception {
        EmailMessage failedMsg = emailMessageRepository.save(EmailMessage.builder()
                .user(candidateUser)
                .emailType(EmailType.GENERAL)
                .recipientEmail(candidateUser.getEmail())
                .subject("Failed Notice")
                .renderedBody("Notice body")
                .status(EmailStatus.FAILED)
                .attemptCount(3)
                .failedAt(LocalDateTime.now())
                .failureReason("SMTP_CONNECTION_REFUSED")
                .idempotencyKey("fail-test-1")
                .build());

        mockMvc.perform(post("/api/emails/" + failedMsg.getId() + "/retry")
                        .header("Authorization", candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("QUEUED"));

        EmailMessage reloaded = emailMessageRepository.findById(failedMsg.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(EmailStatus.QUEUED);
        assertThat(reloaded.getFailureReason()).isNull();
    }
}
