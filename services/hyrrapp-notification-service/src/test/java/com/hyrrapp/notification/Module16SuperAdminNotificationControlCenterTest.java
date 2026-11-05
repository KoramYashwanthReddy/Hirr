package com.hyrrapp.notification;

import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationConsumerInbox;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.repository.NotificationConsumerInboxRepository;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 16: Super Admin Notification Control Center, Global Registry & Operational Dashboard Suite")
class Module16SuperAdminNotificationControlCenterTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private NotificationConsumerInboxRepository consumerInboxRepository;

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";

    private String superAdminToken;
    private String superAdminUnderscoreToken;
    private String candidateUserToken;
    private String recruiterUserToken;
    private String companyAdminToken;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        notificationRepository.deleteAll();
        deliveryRecordRepository.deleteAll();
        consumerInboxRepository.deleteAll();

        superAdminToken = generateJwt(1L, "superadmin@hyrrapp.com", "SUPERADMIN", null);
        superAdminUnderscoreToken = generateJwt(2L, "root@hyrrapp.com", "SUPER_ADMIN", null);
        candidateUserToken = generateJwt(101L, "candidate@hyrrapp.com", "USER", null);
        recruiterUserToken = generateJwt(102L, "recruiter@hyrrapp.com", "RECRUITER", 10L);
        companyAdminToken = generateJwt(103L, "companyadmin@hyrrapp.com", "COMPANY_ADMIN", 10L);
    }

    private String generateJwt(Long userId, String email, String role, Long companyId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000));
        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return builder.signWith(key).compact();
    }

    @Test
    @DisplayName("1. RBAC: Unauthenticated, USER, RECRUITER, and COMPANY_ADMIN are rejected; SUPERADMIN & SUPER_ADMIN succeed")
    void testControlCenterRoleBasedAccessControl() throws Exception {
        // 1. Unauthenticated -> 401
        mockMvc.perform(get("/api/v1/admin/notification-control-center/registry"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/v1/admin/notification-control-center/dashboard"))
                .andExpect(status().isUnauthorized());

        // 2. Forged X-User-Role header without internal service key -> 401
        mockMvc.perform(get("/api/v1/admin/notification-control-center/inventory")
                        .header("X-User-Id", "1")
                        .header("X-User-Role", "SUPER_ADMIN"))
                .andExpect(status().isUnauthorized());

        // 3. Standard USER, RECRUITER, and COMPANY_ADMIN -> 403 Forbidden
        mockMvc.perform(get("/api/v1/admin/notification-control-center/registry")
                        .header("Authorization", "Bearer " + candidateUserToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/v1/admin/notification-control-center/dashboard")
                        .header("Authorization", "Bearer " + recruiterUserToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/notification-control-center/failures")
                        .header("Authorization", "Bearer " + companyAdminToken))
                .andExpect(status().isForbidden());

        // 4. SUPERADMIN and SUPER_ADMIN -> 200 OK on both primary and compatible gateway routes
        mockMvc.perform(get("/api/v1/admin/notification-control-center/registry")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/admin/notification-deliveries/control-center/inventory")
                        .header("Authorization", "Bearer " + superAdminUnderscoreToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("2. Global Notification Registry: Catalog completeness, search, producer/purpose filters, sorting & bounded pagination")
    void testGlobalNotificationRegistryFilteringSortingAndPagination() throws Exception {
        // Seed 2 INTERVIEW_CREATED notifications in the last 24h to verify observedVolume24h enrichment
        notificationRepository.save(Notification.builder()
                .userId(501L)
                .tenantId(10L)
                .type(NotificationType.INTERVIEW_CREATED)
                .channel(NotificationChannel.EMAIL)
                .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                .status(NotificationStatus.UNREAD)
                .title("Interview Scheduled")
                .message("Your technical interview is scheduled")
                .build());
        notificationRepository.save(Notification.builder()
                .userId(502L)
                .tenantId(10L)
                .type(NotificationType.INTERVIEW_CREATED)
                .channel(NotificationChannel.IN_APP)
                .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                .status(NotificationStatus.READ)
                .title("Interview Scheduled 2")
                .message("Your system design interview is scheduled")
                .build());

        // Query registry filtered by producer=hyrrapp-interview-service and sorted by volume desc
        mockMvc.perform(get("/api/v1/admin/notification-control-center/registry")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("producer", "hyrrapp-interview-service")
                        .param("sortBy", "volume")
                        .param("sortDir", "desc")
                        .param("page", "0")
                        .param("size", "200")) // Should be bounded to max 50
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(50))
                .andExpect(jsonPath("$.data.summary.totalRegisteredTypes").value(NotificationType.values().length))
                .andExpect(jsonPath("$.data.items[0].type").value("INTERVIEW_CREATED"))
                .andExpect(jsonPath("$.data.items[0].producingService").value("hyrrapp-interview-service"))
                .andExpect(jsonPath("$.data.items[0].observedVolume24h").value(2))
                .andExpect(jsonPath("$.data.items[0].contractVersion").value("v1"))
                .andExpect(jsonPath("$.data.items[0].supportedChannels", hasItem("IN_APP")))
                .andExpect(jsonPath("$.data.items[0].plannedChannels", hasItem("SMS")));

        // Filter by purpose=ESSENTIAL_SECURITY_AND_COMPLIANCE
        mockMvc.perform(get("/api/v1/admin/notification-control-center/registry")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("purpose", "ESSENTIAL_SECURITY_AND_COMPLIANCE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(11))
                .andExpect(jsonPath("$.data.items[0].consentPolicy").value("MANDATORY_NON_OVERRIDABLE"));
    }

    @Test
    @DisplayName("3. Service & Dependency Inventory: Reports live DB connectivity and distinguishes OPERATIONAL vs SIMULATED vs PLANNED")
    void testServiceAndDependencyInventoryTruthfulness() throws Exception {
        mockMvc.perform(get("/api/v1/admin/notification-control-center/inventory")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.databaseConnected").value(true))
                .andExpect(jsonPath("$.data.overallStatus").value("OPERATIONAL_WITH_SIMULATED_CHANNELS"))
                .andExpect(jsonPath("$.data.totalComponents").value(8))
                .andExpect(jsonPath("$.data.components[?(@.componentId == 'hyrrapp-notification-service')].status", hasItem("OPERATIONAL")))
                .andExpect(jsonPath("$.data.components[?(@.componentId == 'notification-email-adapter')].status", hasItem("SIMULATED")))
                .andExpect(jsonPath("$.data.components[?(@.componentId == 'notification-sms-push-channels')].status", hasItem("PLANNED")));
    }

    @Test
    @DisplayName("4. Operational Dashboard Metrics: Accurate time-window aggregation, honest availability metadata & 400 on invalid ranges")
    void testOperationalDashboardMetricsAndValidation() throws Exception {
        LocalDateTime now = LocalDateTime.now();

        // Seed 1 recent notification (inside 24h) and 1 historical notification (10 days ago, outside 24h but inside 30d)
        notificationRepository.save(Notification.builder()
                .userId(601L)
                .tenantId(10L)
                .type(NotificationType.APPLICATION_CREATED)
                .channel(NotificationChannel.IN_APP)
                .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                .status(NotificationStatus.UNREAD)
                .title("Recent Application")
                .message("Candidate applied")
                .createdAt(now.minusHours(2))
                .updatedAt(now.minusHours(2))
                .build());

        notificationRepository.save(Notification.builder()
                .userId(601L)
                .tenantId(10L)
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .channel(NotificationChannel.EMAIL)
                .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                .status(NotificationStatus.READ)
                .title("Historical Status Update")
                .message("Application reviewed 10 days ago")
                .createdAt(now.minusDays(10))
                .updatedAt(now.minusDays(10))
                .build());

        // Seed delivery records (1 SENT, 1 FAILED, 1 SUPPRESSED in 24h)
        deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .userId(601L)
                .recipientEmail("candidate1@example.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.SENT)
                .subject("Delivered Email")
                .createdAt(now.minusHours(1))
                .build());
        deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .userId(602L)
                .recipientEmail("candidate2@example.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.FAILED)
                .subject("Failed Email")
                .failureReason("SMTP timeout")
                .createdAt(now.minusHours(1))
                .build());
        deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .userId(603L)
                .recipientEmail("candidate3@example.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED)
                .subject("Suppressed Email")
                .failureReason("SUPPRESSED_BY_CONSENT_POLICY:GLOBAL_NOTIFICATIONS_DISABLED")
                .createdAt(now.minusHours(1))
                .build());

        // Seed consumer inbox records
        consumerInboxRepository.save(NotificationConsumerInbox.builder()
                .eventId("evt-ok-1")
                .consumerName("notification-domain-consumer")
                .eventType("APPLICATION_CREATED")
                .status("PROCESSED")
                .createdAt(now.minusMinutes(30))
                .build());
        consumerInboxRepository.save(NotificationConsumerInbox.builder()
                .eventId("evt-quarantine-1")
                .consumerName("notification-domain-consumer")
                .eventType("INTERVIEW_CREATED")
                .status("QUARANTINED")
                .lastError("Invalid payload schema")
                .createdAt(now.minusMinutes(15))
                .build());

        // Verify 24h dashboard summary
        mockMvc.perform(get("/api/v1/admin/notification-control-center/dashboard")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("window", "24h"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.window").value("24h"))
                .andExpect(jsonPath("$.data.notifications.totalInWindow").value(1))
                .andExpect(jsonPath("$.data.notifications.unreadInWindow").value(1))
                .andExpect(jsonPath("$.data.deliveries.totalAttemptsInWindow").value(3))
                .andExpect(jsonPath("$.data.deliveries.sent").value(1))
                .andExpect(jsonPath("$.data.deliveries.failed").value(1))
                .andExpect(jsonPath("$.data.deliveries.suppressed").value(1))
                .andExpect(jsonPath("$.data.consumerInbox.totalEventsInWindow").value(2))
                .andExpect(jsonPath("$.data.consumerInbox.quarantinedInWindow").value(1))
                .andExpect(jsonPath("$.data.metricAvailability['notifications.totalInWindow']").value("EXACT_DB_QUERY"))
                .andExpect(jsonPath("$.data.metricAvailability['externalSmtpProviderBounceWebhookLatency']").value("UNAVAILABLE_IN_CURRENT_ARCHITECTURE"));

        // Verify 30d dashboard summary includes historical notification
        mockMvc.perform(get("/api/v1/admin/notification-control-center/dashboard")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("window", "30d"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.notifications.totalInWindow").value(2));

        // Verify invalid window returns 400 Bad Request
        mockMvc.perform(get("/api/v1/admin/notification-control-center/dashboard")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("window", "invalid_window"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Verify inverted custom from > to returns 400 Bad Request
        mockMvc.perform(get("/api/v1/admin/notification-control-center/dashboard")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("from", "2026-10-30T12:00:00")
                        .param("to", "2026-10-20T12:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("5. Sanitized Failure Inspection: Masks recipient emails and redacts embedded JWTs/secrets from failure diagnostics")
    void testSanitizedFailuresRedactsPiiAndSecrets() throws Exception {
        String rawLeakToken = "Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTYifQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c";

        deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .userId(701L)
                .recipientEmail("alice.candidate@example.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.FAILED)
                .emailType("INTERVIEW_CREATED")
                .subject("Confidential invite with " + rawLeakToken)
                .failureReason("SMTP auth failed with password=mySuperSecretSmtpPass123 and token " + rawLeakToken)
                .attemptCount(3)
                .build());

        consumerInboxRepository.save(NotificationConsumerInbox.builder()
                .eventId("evt-bad-secret-99")
                .consumerName("notification-domain-consumer")
                .tenantId("42")
                .eventType("COMPANY_INVITATION")
                .status("QUARANTINED")
                .attemptCount(4)
                .lastError("Downstream call rejected api_key=sk_live_9988776655")
                .build());

        mockMvc.perform(get("/api/v1/admin/notification-control-center/failures")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .param("window", "7d")
                        .param("source", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.privacySanitized").value(true))
                .andExpect(jsonPath("$.data.totalElements", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$.data.items[?(@.failureSource == 'DELIVERY_RECORD')].maskedRecipient", hasItem("al***@example.com")))
                .andExpect(jsonPath("$.data.items[?(@.failureSource == 'DELIVERY_RECORD')].maskedRecipient", not(hasItem("alice.candidate@example.com"))))
                .andExpect(jsonPath("$.data.items[?(@.failureSource == 'DELIVERY_RECORD')].sanitizedError", hasItem(containsString("[REDACTED_SECRET]"))))
                .andExpect(jsonPath("$.data.items[?(@.failureSource == 'DELIVERY_RECORD')].sanitizedError", hasItem(containsString("[REDACTED_TOKEN]"))))
                .andExpect(jsonPath("$.data.items[?(@.failureSource == 'DELIVERY_RECORD')].sanitizedError", not(hasItem(containsString("mySuperSecretSmtpPass123")))))
                .andExpect(jsonPath("$.data.items[?(@.failureSource == 'CONSUMER_INBOX')].sanitizedError", hasItem(containsString("[REDACTED_SECRET]"))))
                .andExpect(jsonPath("$.data.items[?(@.failureSource == 'CONSUMER_INBOX')].sanitizedError", not(hasItem(containsString("sk_live_9988776655")))));
    }
}
