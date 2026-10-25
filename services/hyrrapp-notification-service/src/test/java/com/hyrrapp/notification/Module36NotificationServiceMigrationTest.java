package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.EmailNotificationService;
import com.hyrrapp.notification.service.NotificationDomainEventConsumer;
import com.hyrrapp.notification.service.NotificationReminderScheduler;
import com.hyrrapp.notification.service.NotificationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 36: Notification Service & Delivery Automation Migration Verification Suite")
class Module36NotificationServiceMigrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private EmailNotificationService emailNotificationService;

    @Autowired
    private NotificationDomainEventConsumer domainEventConsumer;

    @Autowired
    private NotificationReminderScheduler reminderScheduler;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";

    private String userAToken;
    private String userBToken;
    private String adminToken;

    private final Long userAId = 101L;
    private final Long userBId = 102L;
    private final Long adminId = 999L;

    private String generateToken(Long userId, String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key)
                .compact();
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        notificationRepository.deleteAll();
        preferenceRepository.deleteAll();
        deliveryRecordRepository.deleteAll();

        userAToken = generateToken(userAId, "alice@example.com", "USER");
        userBToken = generateToken(userBId, "bob@example.com", "USER");
        adminToken = generateToken(adminId, "admin@example.com", "ADMIN");
    }

    @Test
    @DisplayName("Test 1: In-app notification creation, unread count, pagination, and mark-as-read transitions")
    void testNotificationCreationAndLifecycle() throws Exception {
        // Create 2 notifications for User A
        notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(userAId)
                .userEmail("alice@example.com")
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .title("Application Shortlisted")
                .message("Your application for Senior Java Engineer has progressed.")
                .relatedResourceType(RelatedResourceType.APPLICATION)
                .relatedResourceId(501L)
                .idempotencyKey("notif-test-1")
                .build());

        notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(userAId)
                .userEmail("alice@example.com")
                .type(NotificationType.INTERVIEW_CREATED)
                .title("Technical Interview Scheduled")
                .message("Your technical round is scheduled for tomorrow at 2 PM.")
                .relatedResourceType(RelatedResourceType.INTERVIEW)
                .relatedResourceId(701L)
                .idempotencyKey("notif-test-2")
                .build());

        // Check unread count via /api/notifications/unread-count
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(2));

        // Get notifications list via /api/notifications
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2));

        Long firstId = notificationRepository.findByUserId(userAId, org.springframework.data.domain.Pageable.unpaged())
                .getContent().get(0).getId();

        // Mark first notification as read via PATCH /api/notifications/{id}/read
        mockMvc.perform(patch("/api/notifications/" + firstId + "/read")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READ"));

        // Unread count should now be 1
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(1));

        // Mark all as read via POST /api/notifications/read-all
        mockMvc.perform(post("/api/notifications/read-all")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.markedCount").value(1));

        // Unread count should now be 0
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(0));

        // Dismiss first notification via DELETE /api/notifications/{id}
        mockMvc.perform(delete("/api/notifications/" + firstId)
                        .header("Authorization", userAToken))
                .andExpect(status().isOk());

        assertThat(notificationRepository.findById(firstId)).isEmpty();
    }

    @Test
    @DisplayName("Test 2: Cross-user isolation - User B cannot read, mark read, or delete User A's notifications")
    void testCrossUserIsolation() throws Exception {
        Notification userANotif = notificationRepository.save(Notification.builder()
                .userId(userAId)
                .userEmail("alice@example.com")
                .type(NotificationType.APPLICATION_CREATED)
                .title("Alice's Private Notice")
                .message("Confidential details for User A.")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey("alice-priv-1")
                .build());

        // User B attempts to get User A's notification -> 404 Not Found
        mockMvc.perform(get("/api/notifications/" + userANotif.getId())
                        .header("Authorization", userBToken))
                .andExpect(status().isNotFound());

        // User B attempts to mark User A's notification as read -> 404 Not Found
        mockMvc.perform(patch("/api/notifications/" + userANotif.getId() + "/read")
                        .header("Authorization", userBToken))
                .andExpect(status().isNotFound());

        // User B attempts to delete User A's notification -> 404 Not Found
        mockMvc.perform(delete("/api/notifications/" + userANotif.getId())
                        .header("Authorization", userBToken))
                .andExpect(status().isNotFound());

        // Verify User A's notification remains intact and UNREAD
        Notification intact = notificationRepository.findById(userANotif.getId()).orElseThrow();
        assertThat(intact.getStatus()).isEqualTo(NotificationStatus.UNREAD);
    }

    @Test
    @DisplayName("Test 3: Preference enforcement - category suppression and channel gating")
    void testNotificationPreferenceGating() throws Exception {
        // Disable interview notifications for User A via /api/notifications/preferences
        UpdateNotificationPreferenceRequest request = UpdateNotificationPreferenceRequest.builder()
                .enabled(true)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(true)
                .interviewNotificationsEnabled(false)
                .interviewReminderNotificationsEnabled(true)
                .generalNotificationsEnabled(true)
                .inAppNotificationsEnabled(true)
                .emailNotificationsEnabled(true)
                .build();

        mockMvc.perform(put("/api/notifications/preferences")
                        .header("Authorization", userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.interviewNotificationsEnabled").value(false));

        // Attempt to create interview notification -> suppressed
        var suppressed = notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(userAId)
                .type(NotificationType.INTERVIEW_CREATED)
                .title("Interview Scheduled")
                .message("This interview notification should be suppressed by preference.")
                .idempotencyKey("suppressed-key-1")
                .build());

        assertThat(suppressed).isNull();
        assertThat(notificationRepository.findByIdempotencyKey("suppressed-key-1")).isEmpty();

        // Application status notification remains enabled -> succeeds
        var allowed = notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(userAId)
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .title("Application Progressed")
                .message("Your application is now under hiring manager review.")
                .idempotencyKey("allowed-key-1")
                .build());

        assertThat(allowed).isNotNull();
        assertThat(notificationRepository.findByIdempotencyKey("allowed-key-1")).isPresent();
    }

    @Test
    @DisplayName("Test 4: Global notification disabling suppresses all notifications")
    void testGlobalPreferenceDisabling() throws Exception {
        UpdateNotificationPreferenceRequest globalOff = UpdateNotificationPreferenceRequest.builder()
                .enabled(false)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(true)
                .interviewNotificationsEnabled(true)
                .interviewReminderNotificationsEnabled(true)
                .generalNotificationsEnabled(true)
                .build();

        mockMvc.perform(put("/api/notification-preferences")
                        .header("Authorization", userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(globalOff)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));

        var result = notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(userAId)
                .type(NotificationType.APPLICATION_CREATED)
                .title("Notice")
                .message("Notice message")
                .idempotencyKey("global-off-key")
                .build());

        assertThat(result).isNull();
        assertThat(notificationRepository.findByIdempotencyKey("global-off-key")).isEmpty();
    }

    @Test
    @DisplayName("Test 5: Idempotency deduplication prevents duplicate notification creation")
    void testIdempotencyDeduplication() {
        CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                .userId(userAId)
                .type(NotificationType.APPLICATION_CREATED)
                .title("Offer Extended")
                .message("Congratulations on the formal offer.")
                .idempotencyKey("idempotent-test-unique")
                .build();

        var first = notificationService.createNotification(cmd);
        assertThat(first).isNotNull();

        var second = notificationService.createNotification(cmd);
        assertThat(second).isNotNull();
        assertThat(second.getId()).isEqualTo(first.getId());

        assertThat(notificationRepository.countByUserIdAndStatus(userAId, NotificationStatus.UNREAD)).isEqualTo(1);
    }

    @Test
    @DisplayName("Test 6: Multi-channel email delivery records audit attempt and escapes HTML")
    void testEmailDeliveryAndHtmlSanitization() {
        Notification notif = Notification.builder()
                .userId(userAId)
                .userEmail("alice@example.com")
                .type(NotificationType.GENERAL)
                .title("Notice with <script>alert(1)</script>")
                .message("Message containing <a href='evil.com'>click</a> & \"quotes\"")
                .idempotencyKey("email-sanitization-key")
                .build();
        notif = notificationRepository.save(notif);

        NotificationDeliveryRecord record = emailNotificationService.dispatchEmail(
                userAId, "alice@example.com", notif);

        assertThat(record).isNotNull();
        assertThat(record.getStatus()).isEqualTo(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
        assertThat(record.getChannel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(record.getRecipientEmail()).isEqualTo("alice@example.com");

        // Verify HTML escaping utility
        String escaped = emailNotificationService.escapeHtml("<script>\"test\" & 'tag'</script>");
        assertThat(escaped).doesNotContain("<script>");
        assertThat(escaped).contains("&lt;script&gt;");
        assertThat(escaped).contains("&quot;test&quot;");
        assertThat(escaped).contains("&amp;");
    }

    @Test
    @DisplayName("Test 7: Domain event consumer ingests events idempotently")
    void testDomainEventConsumerIngestion() {
        String eventId = UUID.randomUUID().toString();

        NotificationDomainEventConsumer.IngestedDomainEvent domainEvent =
                NotificationDomainEventConsumer.IngestedDomainEvent.builder()
                        .eventId(eventId)
                        .eventType("APPLICATION_STATUS_CHANGED")
                        .aggregateType("APPLICATION")
                        .aggregateId(303L)
                        .userId(userAId)
                        .userEmail("alice@example.com")
                        .payload(Map.of(
                                "jobTitle", "Staff Architect",
                                "company", "Acme Enterprise",
                                "status", "FINAL_ROUND"
                        ))
                        .build();

        // Ingest domain event
        domainEventConsumer.handleDomainEvent(domainEvent);

        // Verify notification was created
        var notifOpt = notificationRepository.findByIdempotencyKey("notif-domain-" + eventId);
        assertThat(notifOpt).isPresent();
        Notification notif = notifOpt.get();
        assertThat(notif.getTitle()).isEqualTo("Application Status Updated");
        assertThat(notif.getMessage()).contains("Staff Architect").contains("Acme Enterprise");

        // Duplicate event delivery does not create second notification
        domainEventConsumer.handleDomainEvent(domainEvent);
        assertThat(notificationRepository.countByUserIdAndStatus(userAId, NotificationStatus.UNREAD)).isEqualTo(1);
    }

    @Test
    @DisplayName("Test 8: Admin delivery diagnostics endpoint enforces RBAC and returns statistics")
    void testAdminDeliveryDiagnostics() throws Exception {
        // User A (ROLE_USER) attempting admin endpoint -> 403 Forbidden
        mockMvc.perform(get("/api/admin/notification-deliveries")
                        .header("Authorization", userAToken))
                .andExpect(status().isForbidden());

        // Create a delivery record
        NotificationDeliveryRecord record = deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .userId(userAId)
                .recipientEmail("alice@example.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.DELIVERED)
                .subject("Welcome to HirrApp")
                .providerMessageId("smtp-prov-1001")
                .idempotencyKey("admin-test-deliv-1")
                .build());

        // Admin (ROLE_ADMIN) accessing delivery list -> 200 OK
        mockMvc.perform(get("/api/admin/notification-deliveries")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].recipientEmail").value("alice@example.com"));

        // Admin accessing stats -> 200 OK
        mockMvc.perform(get("/api/admin/notification-deliveries/stats")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.delivered").value(1))
                .andExpect(jsonPath("$.data.totalTracked").value(1));

        // Admin accessing delivery by ID -> 200 OK
        mockMvc.perform(get("/api/admin/notification-deliveries/" + record.getId())
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providerMessageId").value("smtp-prov-1001"));
    }

    @Test
    @DisplayName("Test 9: Internal dispatch and creation requires internal service key")
    void testInternalDispatchSecurity() throws Exception {
        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(userAId)
                .type(NotificationType.COMPANY_APPROVED)
                .title("Company Verified")
                .message("Your company workspace has been activated.")
                .idempotencyKey("internal-key-1")
                .build();

        // Without internal secret key -> 403 Forbidden
        mockMvc.perform(post("/internal/notifications/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isForbidden());

        // With valid internal key and approved caller -> 200 OK
        mockMvc.perform(post("/internal/notifications/create")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Service-Key", "internal-service-secret-key-min-32-chars-long")
                        .header("X-Caller-Service", "gateway")
                        .content(objectMapper.writeValueAsString(command)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Company Verified"));

        assertThat(notificationRepository.findByIdempotencyKey("internal-key-1")).isPresent();
    }

    @Test
    @DisplayName("Test 10: Scheduled reminder retry bounded handling")
    void testReminderSchedulerRetry() {
        Notification notif = notificationRepository.save(Notification.builder()
                .userId(userAId)
                .userEmail("alice@example.com")
                .type(NotificationType.GENERAL)
                .title("Retry Notice")
                .message("Retry Notice Body")
                .idempotencyKey("retry-scheduler-key")
                .build());

        NotificationDeliveryRecord failed = deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .notificationId(notif.getId())
                .userId(userAId)
                .recipientEmail("alice@example.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.FAILED)
                .attemptCount(1)
                .failureReason("SIMULATED_TRANSIENT_TIMEOUT")
                .idempotencyKey("retry-scheduler-key")
                .build());

        // Run scheduler
        reminderScheduler.retryFailedDeliveries();

        // Record should have been re-evaluated and delivered in simulated mode
        NotificationDeliveryRecord updated = deliveryRecordRepository.findById(failed.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
    }
}
