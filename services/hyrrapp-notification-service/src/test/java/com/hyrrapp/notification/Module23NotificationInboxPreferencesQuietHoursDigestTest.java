package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.delivery.EmailDeliveryResult;
import com.hyrrapp.notification.delivery.EmailDeliveryService;
import com.hyrrapp.notification.delivery.EmailSubmissionState;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationDigestBatchResponse;
import com.hyrrapp.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.repository.*;
import com.hyrrapp.notification.service.NotificationDigestService;
import com.hyrrapp.notification.service.NotificationService;
import com.hyrrapp.notification.service.QuietHoursEvaluationService;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 23: Notification Inbox, Preferences, Read/Unread State, Quiet Hours, Consent & Digest Verification Suite")
class Module23NotificationInboxPreferencesQuietHoursDigestTest {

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
    private NotificationDigestBatchRepository digestBatchRepository;

    @Autowired
    private NotificationDigestItemRepository digestItemRepository;

    @Autowired
    private EmailRecipientSuppressionRepository suppressionRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private QuietHoursEvaluationService quietHoursEvaluationService;

    @Autowired
    private NotificationDigestService digestService;

    @Autowired
    private EmailSuppressionAndRecoveryService suppressionAndRecoveryService;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";

    private final Long userAId = 301L;
    private final Long userBId = 302L;
    private final Long tenant10Id = 10L;

    private String userAToken;
    private String userBToken;

    private String generateToken(Long userId, String email, String role, Long companyId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000));
        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return "Bearer " + builder.signWith(key).compact();
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        digestItemRepository.deleteAll();
        digestBatchRepository.deleteAll();
        deliveryRecordRepository.deleteAll();
        notificationRepository.deleteAll();
        preferenceRepository.deleteAll();
        suppressionRepository.deleteAll();

        userAToken = generateToken(userAId, "alice@tenant10.com", "USER", tenant10Id);
        userBToken = generateToken(userBId, "bob@tenant10.com", "USER", tenant10Id);
    }

    @Test
    @DisplayName("M23-01: List inbox with pagination, deterministic tie-breaker sorting, and unread counts")
    void testInboxRetrievalPaginationSortingAndDeterministicOrder() throws Exception {
        // Create 3 notifications for User A
        for (int i = 1; i <= 3; i++) {
            notificationService.createNotification(CreateNotificationCommand.builder()
                    .tenantId(tenant10Id)
                    .userId(userAId)
                    .userEmail("alice@tenant10.com")
                    .type(NotificationType.APPLICATION_CREATED)
                    .title("Application Event #" + i)
                    .message("Application details for step " + i)
                    .idempotencyKey("m23-inbox-" + i)
                    .build());
        }

        // 1. Retrieve page 0, size 2, sorted desc
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", userAToken)
                        .param("page", "0")
                        .param("size", "2")
                        .param("sortDirection", "desc")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.content[0].title").value("Application Event #3"))
                .andExpect(jsonPath("$.data.content[1].title").value("Application Event #2"));

        // 2. Unread count endpoint
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", userAToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.count").value(3));
    }

    @Test
    @DisplayName("M23-02: Status and category filtering in inbox")
    void testInboxFiltersByStatusAndCategory() throws Exception {
        // Notification 1: APPLICATION_CREATED (Unread)
        notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.APPLICATION_CREATED)
                .title("Application 1")
                .message("App 1 msg")
                .idempotencyKey("m23-filter-1")
                .build());

        // Notification 2: INTERVIEW_CREATED (Read)
        var notif2 = notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.INTERVIEW_CREATED)
                .title("Interview 1")
                .message("Interview 1 msg")
                .idempotencyKey("m23-filter-2")
                .build());
        notificationService.markAsRead(notif2.getId(), userAId);

        // Filter: status=READ
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", userAToken)
                        .param("status", "READ")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("Interview 1"));

        // Filter: status=UNREAD
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", userAToken)
                        .param("status", "UNREAD")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("Application 1"));

        // Filter: category=interviews
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", userAToken)
                        .param("category", "interviews")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("Interview 1"));
    }

    @Test
    @DisplayName("M23-03: Security & IDOR/BOLA protection: User B cannot access User A's notifications or preferences")
    void testUnauthenticatedAndUnauthorizedAccessProtection() throws Exception {
        var notifA = notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.GENERAL)
                .title("Alice Private Alert")
                .message("Secret alert")
                .idempotencyKey("m23-sec-1")
                .build());

        // 1. Unauthenticated request rejected
        mockMvc.perform(get("/api/notifications/" + notifA.getId()))
                .andExpect(status().isUnauthorized());

        // 2. User B tries to get User A's notification -> 404 Not Found (no leakage of existence)
        mockMvc.perform(get("/api/notifications/" + notifA.getId())
                        .header("Authorization", userBToken))
                .andExpect(status().isNotFound());

        // 3. User B tries to mark User A's notification as read -> 404 Not Found
        mockMvc.perform(patch("/api/notifications/" + notifA.getId() + "/read")
                        .header("Authorization", userBToken))
                .andExpect(status().isNotFound());

        // 4. User B tries to mark User A's notification as unread -> 404 Not Found
        mockMvc.perform(patch("/api/notifications/" + notifA.getId() + "/unread")
                        .header("Authorization", userBToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("M23-04: Mark notification as read and unread idempotently with correct timestamps")
    void testMarkAsReadAndUnreadIdempotency() throws Exception {
        var notif = notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.APPLICATION_CREATED)
                .title("Mark Read/Unread Test")
                .message("Testing toggle transitions")
                .idempotencyKey("m23-toggle-1")
                .build());

        assertThat(notif.getStatus()).isEqualTo(NotificationStatus.UNREAD);
        assertThat(notif.getReadAt()).isNull();

        // 1. Mark as READ
        MvcResult readResult1 = mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/read")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READ"))
                .andExpect(jsonPath("$.data.readAt").isNotEmpty())
                .andReturn();

        Notification readEntity = notificationRepository.findById(notif.getId()).orElseThrow();
        LocalDateTime firstReadTimestamp = readEntity.getReadAt();
        assertThat(firstReadTimestamp).isNotNull();

        // 2. Idempotent repeat: Mark as READ again does not mutate original readAt
        mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/read")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READ"));

        Notification readEntity2 = notificationRepository.findById(notif.getId()).orElseThrow();
        assertThat(readEntity2.getReadAt()).isEqualTo(firstReadTimestamp);

        // 3. Mark as UNREAD
        mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/unread")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UNREAD"))
                .andExpect(jsonPath("$.data.readAt").doesNotExist());

        Notification unreadEntity = notificationRepository.findById(notif.getId()).orElseThrow();
        assertThat(unreadEntity.getStatus()).isEqualTo(NotificationStatus.UNREAD);
        assertThat(unreadEntity.getReadAt()).isNull();

        // 4. Idempotent repeat: Mark as UNREAD again
        mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/unread")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UNREAD"));
    }

    @Test
    @DisplayName("M23-05: Mark all as read is safely scoped to authenticated caller and tenant")
    void testMarkAllAsReadScopedToUserAndTenant() throws Exception {
        // 2 for Alice, 2 for Bob
        notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id).userId(userAId).userEmail("alice@tenant10.com")
                .type(NotificationType.APPLICATION_CREATED).title("Alice 1").message("msg")
                .idempotencyKey("m23-all-a1").build());
        notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id).userId(userAId).userEmail("alice@tenant10.com")
                .type(NotificationType.APPLICATION_CREATED).title("Alice 2").message("msg")
                .idempotencyKey("m23-all-a2").build());

        notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id).userId(userBId).userEmail("bob@tenant10.com")
                .type(NotificationType.APPLICATION_CREATED).title("Bob 1").message("msg")
                .idempotencyKey("m23-all-b1").build());

        // Alice marks all as read
        mockMvc.perform(patch("/api/notifications/read-all")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.markedCount").value(2));

        // Alice unread count is 0
        assertThat(notificationService.getUnreadCount(userAId).getCount()).isEqualTo(0);

        // Bob unread count is still 1
        assertThat(notificationService.getUnreadCount(userBId).getCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("M23-06: User preferences defaults, updates, and server-side validation")
    void testPreferencesDefaultsAndUpdates() throws Exception {
        // 1. Get default preferences
        mockMvc.perform(get("/api/notifications/preferences")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.emailNotificationsEnabled").value(true))
                .andExpect(jsonPath("$.data.quietHoursEnabled").value(false))
                .andExpect(jsonPath("$.data.timezone").value("UTC"))
                .andExpect(jsonPath("$.data.digestEnabled").value(false))
                .andExpect(jsonPath("$.data.digestFrequency").value("DAILY"));

        // 2. Update preferences with quiet hours and digest
        UpdateNotificationPreferenceRequest updateReq = UpdateNotificationPreferenceRequest.builder()
                .enabled(true)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(true)
                .interviewNotificationsEnabled(true)
                .interviewReminderNotificationsEnabled(true)
                .generalNotificationsEnabled(true)
                .emailNotificationsEnabled(true)
                .inAppNotificationsEnabled(true)
                .quietHoursEnabled(true)
                .quietHoursStart("23:00")
                .quietHoursEnd("07:00")
                .timezone("America/New_York")
                .digestEnabled(true)
                .digestFrequency("WEEKLY")
                .build();

        mockMvc.perform(put("/api/notifications/preferences")
                        .header("Authorization", userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quietHoursEnabled").value(true))
                .andExpect(jsonPath("$.data.quietHoursStart").value("23:00"))
                .andExpect(jsonPath("$.data.quietHoursEnd").value("07:00"))
                .andExpect(jsonPath("$.data.timezone").value("America/New_York"))
                .andExpect(jsonPath("$.data.digestEnabled").value(true))
                .andExpect(jsonPath("$.data.digestFrequency").value("WEEKLY"));

        // Verify dual endpoint (/api/notification-preferences)
        mockMvc.perform(get("/api/notification-preferences")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.timezone").value("America/New_York"));
    }

    @Test
    @DisplayName("M23-07: Invalid timezone and invalid quiet hour strings are rejected with 400 Bad Request")
    void testInvalidTimezoneAndInvalidQuietHoursRejected() throws Exception {
        UpdateNotificationPreferenceRequest badTzReq = UpdateNotificationPreferenceRequest.builder()
                .enabled(true)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(true)
                .interviewNotificationsEnabled(true)
                .interviewReminderNotificationsEnabled(true)
                .generalNotificationsEnabled(true)
                .timezone("Invalid/NonExistent_Zone")
                .build();

        mockMvc.perform(put("/api/notifications/preferences")
                        .header("Authorization", userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badTzReq)))
                .andExpect(status().isBadRequest());

        UpdateNotificationPreferenceRequest badTimeReq = UpdateNotificationPreferenceRequest.builder()
                .enabled(true)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(true)
                .interviewNotificationsEnabled(true)
                .interviewReminderNotificationsEnabled(true)
                .generalNotificationsEnabled(true)
                .quietHoursStart("25:99")
                .build();

        mockMvc.perform(put("/api/notifications/preferences")
                        .header("Authorization", userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badTimeReq)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("M23-08: Timezone-aware quiet hours calculations (same day, crossing midnight, boundaries)")
    void testQuietHoursCalculationsAcrossTimezonesAndBoundaries() {
        // Case 1: Window crossing midnight (22:00 to 08:00) in UTC
        NotificationPreference crossMidnightPref = NotificationPreference.builder()
                .quietHoursEnabled(true)
                .quietHoursStart("22:00")
                .quietHoursEnd("08:00")
                .timezone("UTC")
                .build();

        // 23:30 UTC -> inside
        Instant at2330Utc = ZonedDateTime.of(2026, 10, 31, 23, 30, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(quietHoursEvaluationService.isInQuietHours(crossMidnightPref, at2330Utc)).isTrue();

        // 04:00 UTC -> inside
        Instant at0400Utc = ZonedDateTime.of(2026, 10, 31, 4, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(quietHoursEvaluationService.isInQuietHours(crossMidnightPref, at0400Utc)).isTrue();

        // 12:00 UTC -> outside
        Instant at1200Utc = ZonedDateTime.of(2026, 10, 31, 12, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(quietHoursEvaluationService.isInQuietHours(crossMidnightPref, at1200Utc)).isFalse();

        // Boundary checks: 22:00:00 is inclusive -> true
        Instant at2200Utc = ZonedDateTime.of(2026, 10, 31, 22, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(quietHoursEvaluationService.isInQuietHours(crossMidnightPref, at2200Utc)).isTrue();

        // Boundary checks: 08:00:00 is exclusive -> false
        Instant at0800Utc = ZonedDateTime.of(2026, 10, 31, 8, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertThat(quietHoursEvaluationService.isInQuietHours(crossMidnightPref, at0800Utc)).isFalse();

        // Case 2: Window within same day (13:00 to 15:00) in Asia/Kolkata
        NotificationPreference sameDayPref = NotificationPreference.builder()
                .quietHoursEnabled(true)
                .quietHoursStart("13:00")
                .quietHoursEnd("15:00")
                .timezone("Asia/Kolkata")
                .build();

        // 14:00 in IST is 08:30 UTC -> inside IST quiet hours
        Instant at1400Ist = ZonedDateTime.of(2026, 10, 31, 14, 0, 0, 0, ZoneId.of("Asia/Kolkata")).toInstant();
        assertThat(quietHoursEvaluationService.isInQuietHours(sameDayPref, at1400Ist)).isTrue();

        // 16:00 in IST -> outside
        Instant at1600Ist = ZonedDateTime.of(2026, 10, 31, 16, 0, 0, 0, ZoneId.of("Asia/Kolkata")).toInstant();
        assertThat(quietHoursEvaluationService.isInQuietHours(sameDayPref, at1600Ist)).isFalse();

        // Case 3: Start == End (22:00 to 22:00) -> 0 duration, not in quiet hours
        NotificationPreference zeroDuration = NotificationPreference.builder()
                .quietHoursEnabled(true)
                .quietHoursStart("22:00")
                .quietHoursEnd("22:00")
                .timezone("UTC")
                .build();
        assertThat(quietHoursEvaluationService.isInQuietHours(zeroDuration, at2200Utc)).isFalse();
    }

    @Test
    @DisplayName("M23-09: Quiet hours deferral vs Essential security exemption")
    void testQuietHoursDeferralVersusEssentialExemption() {
        // Set user A quiet hours active (00:00 to 23:59 covers entire day)
        preferenceRepository.save(NotificationPreference.builder()
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .enabled(true)
                .quietHoursEnabled(true)
                .quietHoursStart("00:00")
                .quietHoursEnd("23:59")
                .timezone("UTC")
                .build());

        // 1. Non-essential notification (APPLICATION_CREATED) during quiet hours -> DEFERRED (PENDING)
        var appNotif = notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.APPLICATION_CREATED)
                .title("Application Update")
                .message("Review completed")
                .idempotencyKey("m23-qh-defer-1")
                .build());

        assertThat(appNotif.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.PENDING);

        // 2. Essential security notification (AUTH_PASSWORD_RESET_REQUESTED) during quiet hours -> NOT deferred, COMPLETED
        var secNotif = notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.AUTH_PASSWORD_RESET_REQUESTED)
                .title("Password Reset Token")
                .message("Your verification code is 123456")
                .idempotencyKey("m23-qh-exempt-1")
                .build());

        assertThat(secNotif.getLifecycleStatus()).isEqualTo(NotificationLifecycleStatus.COMPLETED);
    }

    @Test
    @DisplayName("M23-10: Digest generation, deduplication, item uniqueness, and idempotency")
    void testDigestGenerationDeduplicationAndIdempotency() throws Exception {
        // Enable digest for User A
        preferenceRepository.save(NotificationPreference.builder()
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .enabled(true)
                .emailNotificationsEnabled(true)
                .digestEnabled(true)
                .digestFrequency("DAILY")
                .build());

        // Create 2 candidate notifications
        notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id).userId(userAId).userEmail("alice@tenant10.com")
                .type(NotificationType.APPLICATION_CREATED).title("Digest Notif 1").message("Digest Msg 1")
                .idempotencyKey("m23-dg-1").build());

        notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id).userId(userAId).userEmail("alice@tenant10.com")
                .type(NotificationType.INTERVIEW_CREATED).title("Digest Notif 2").message("Digest Msg 2")
                .idempotencyKey("m23-dg-2").build());

        // Trigger digest via API
        mockMvc.perform(post("/api/notifications/digests/trigger")
                        .header("Authorization", userAToken)
                        .param("frequency", "DAILY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.itemCount").value(2))
                .andExpect(jsonPath("$.data.status").value("DELIVERED"));

        // Idempotency: Triggering again on same day returns existing batch without duplicate sending
        mockMvc.perform(post("/api/notifications/digests/trigger")
                        .header("Authorization", userAToken)
                        .param("frequency", "DAILY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.itemCount").value(2));

        assertThat(digestBatchRepository.findAll()).hasSize(1);
        assertThat(digestItemRepository.findAll()).hasSize(2);

        // Verify digest batch history API
        mockMvc.perform(get("/api/notifications/digests")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].itemCount").value(2));
    }

    @Test
    @DisplayName("M23-11: Recipient suppression list halts digest email submission (Module 22 integration)")
    void testDigestSuppressionIntegration() {
        preferenceRepository.save(NotificationPreference.builder()
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .enabled(true)
                .emailNotificationsEnabled(true)
                .digestEnabled(true)
                .digestFrequency("DAILY")
                .build());

        // Create candidate notification
        notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(tenant10Id).userId(userAId).userEmail("alice@tenant10.com")
                .type(NotificationType.APPLICATION_CREATED).title("Suppressed Digest").message("Test msg")
                .idempotencyKey("m23-supp-dg-1").build());

        // Suppress Alice's email in Module 22 suppression repository
        String email = "alice@tenant10.com";
        suppressionAndRecoveryService.createOrActivateSuppression(
                email,
                EmailRecipientSuppression.SuppressionScope.GLOBAL,
                tenant10Id,
                null,
                EmailRecipientSuppression.SuppressionReason.SPAM_COMPLAINT,
                "SPAM_COMPLAINT",
                "JAKARTA_SMTP",
                "evt-spam-101",
                "test-runner",
                "corr-supp-001"
        );

        // Generate digest
        NotificationDigestBatchResponse res = digestService.generateDigestForUser(
                userAId, "DAILY", null, null, "corr-test-supp"
        );

        assertThat(res).isNotNull();
        assertThat(res.getStatus()).isEqualTo("SUPPRESSED");
        assertThat(res.getErrorReason()).contains("suppression list");
    }
}
