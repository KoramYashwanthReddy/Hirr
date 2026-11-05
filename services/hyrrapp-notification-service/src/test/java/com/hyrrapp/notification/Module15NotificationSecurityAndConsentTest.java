package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.dto.UpdateNotificationPreferenceRequest;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator;
import com.hyrrapp.notification.service.NotificationDomainEventConsumer;
import com.hyrrapp.notification.service.NotificationReminderScheduler;
import com.hyrrapp.notification.service.NotificationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 15: Notification Security, Consent Enforcement, Tenant Isolation & Cross-Service Authorization Suite")
class Module15NotificationSecurityAndConsentTest {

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
    private NotificationConsentPolicyEvaluator consentPolicyEvaluator;

    @Autowired
    private NotificationDomainEventConsumer domainEventConsumer;

    @Autowired
    private NotificationReminderScheduler reminderScheduler;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";
    private static final String WRONG_SECRET = "wrong-untrusted-jwt-signing-secret-key-32-bytes-min!!";
    private static final String INTERNAL_KEY = "internal-service-secret-key-min-32-chars-long";

    private final Long userAId = 301L;
    private final Long userBId = 302L;

    private String validUserATenant10Token;
    private String validUserATenant20Token;
    private String expiredToken;
    private String wrongSignatureToken;

    private String buildToken(Long userId, String email, String role, Long companyId, String secret, long ttlMillis) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date(System.currentTimeMillis() - 60000))
                .expiration(new Date(System.currentTimeMillis() + ttlMillis));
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

        InternalTenantContext.clear();
        notificationRepository.deleteAll();
        preferenceRepository.deleteAll();
        deliveryRecordRepository.deleteAll();

        validUserATenant10Token = buildToken(userAId, "alice@tenant10.com", "USER", 10L, TEST_SECRET, 3600000);
        validUserATenant20Token = buildToken(userAId, "alice@tenant20.com", "USER", 20L, TEST_SECRET, 3600000);
        expiredToken = buildToken(userAId, "alice@tenant10.com", "USER", 10L, TEST_SECRET, -120000);
        wrongSignatureToken = buildToken(userAId, "alice@tenant10.com", "ADMIN", 10L, WRONG_SECRET, 3600000);
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    @Test
    @DisplayName("M15-01, M15-04 & M15-05: Rejects expired/forged JWTs, spoofed X-User-Id/X-User-Role headers, and unauthorized internal caller services")
    void testAuthenticationSpoofedHeadersAndCallerAllowlist() throws Exception {
        // 1. Expired JWT -> 401 Unauthorized
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", expiredToken))
                .andExpect(status().isUnauthorized());

        // 2. Invalid signature JWT -> 401 Unauthorized
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", wrongSignatureToken))
                .andExpect(status().isUnauthorized());

        // 3. Malformed token -> 401 Unauthorized
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer not.a.valid.jwt"))
                .andExpect(status().isUnauthorized());

        // 4. Spoofed X-User-Id and X-User-Role: ADMIN headers WITHOUT internal gateway key -> 401 Unauthorized
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("X-User-Id", String.valueOf(userAId))
                        .header("X-User-Email", "spoofed@attacker.com"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/admin/notification-deliveries")
                        .header("X-User-Id", "999")
                        .header("X-User-Role", "ADMIN"))
                .andExpect(status().isUnauthorized());

        // 5. Gateway-propagated headers WITH valid X-Internal-Service-Key -> 200 OK
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .header("X-User-Id", String.valueOf(userAId))
                        .header("X-User-Email", "alice@tenant10.com")
                        .header("X-User-Role", "USER")
                        .header("X-Company-Id", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 6. Internal endpoint called by unapproved service identity -> 403 Forbidden (UNAUTHORIZED_CALLER_SERVICE)
        CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                .userId(userAId)
                .type(NotificationType.GENERAL)
                .title("Test")
                .message("Test body")
                .build();

        mockMvc.perform(post("/internal/v1/notifications/create")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .header("X-Caller-Service", "untrusted-rogue-worker")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cmd)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED_CALLER_SERVICE"));
    }

    @Test
    @DisplayName("M15-02 & M15-03: Enforces strict cross-tenant isolation on bulk mark-all-read and blocks cross-tenant S2S creation")
    void testCrossTenantBulkOperationsAndServiceBoundaryEnforcement() throws Exception {
        // Seed 2 unread notifications for User A in Tenant 10
        notificationRepository.save(Notification.builder()
                .tenantId(10L)
                .userId(userAId)
                .type(NotificationType.APPLICATION_CREATED)
                .channel(NotificationChannel.IN_APP)
                .title("Tenant 10 Notice")
                .message("Scoped to Tenant 10")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey("m15-t10-1")
                .build());

        // 1. User A authenticated in Tenant 20 calls mark-all-read -> 0 notifications updated in Tenant 10
        mockMvc.perform(patch("/api/v1/notifications/read-all")
                        .header("Authorization", validUserATenant20Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.markedCount").value(0));

        // Verify Tenant 10 notification is still UNREAD
        assertThat(notificationRepository.countTenantSafeByUserIdAndStatus(userAId, NotificationStatus.UNREAD, 10L))
                .isEqualTo(1L);

        // 2. Service bound to Tenant 10 attempting to create a notification for Tenant 20 -> AccessDeniedException
        InternalTenantContext.setTenantId(10L);
        assertThatThrownBy(() -> notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(20L)
                .userId(userAId)
                .type(NotificationType.GENERAL)
                .title("Cross-Tenant Injection")
                .message("Should be rejected")
                .build()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-tenant notification creation is forbidden");
        InternalTenantContext.clear();
    }

    @Test
    @DisplayName("M15-06 & M15-10: Purpose-based consent allows essential security alerts when optional preferences are off, and suppresses queued retries after consent withdrawal")
    void testPurposeBasedConsentAndRetryWithdrawalSuppression() throws Exception {
        // 1. User A disables all optional notifications and email notifications
        UpdateNotificationPreferenceRequest optOutAll = UpdateNotificationPreferenceRequest.builder()
                .enabled(false)
                .applicationNotificationsEnabled(false)
                .applicationStatusNotificationsEnabled(false)
                .interviewNotificationsEnabled(false)
                .interviewReminderNotificationsEnabled(false)
                .generalNotificationsEnabled(false)
                .emailNotificationsEnabled(false)
                .inAppNotificationsEnabled(false)
                .build();

        notificationService.updatePreferences(userAId, optOutAll);

        // 2. Optional recruitment notification (APPLICATION_CREATED) is suppressed -> null
        NotificationResponse optionalResult = notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(userAId)
                .type(NotificationType.APPLICATION_CREATED)
                .title("Optional Recruitment Update")
                .message("Should be suppressed")
                .idempotencyKey("m15-opt-suppressed")
                .build());
        assertThat(optionalResult).isNull();

        // 3. Essential security/compliance alert (COMPANY_SUSPENDED) is allowed under MANDATORY_SECURITY_POLICY
        NotificationResponse securityResult = notificationService.createNotification(CreateNotificationCommand.builder()
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.COMPANY_SUSPENDED)
                .title("Mandatory Account Security Notice")
                .message("Your company workspace was suspended due to a security review.")
                .idempotencyKey("m15-essential-allowed")
                .build());
        assertThat(securityResult).isNotNull();
        assertThat(securityResult.getTitle()).isEqualTo("Mandatory Account Security Notice");

        // 4. TOCTOU / Consent Withdrawal Before Queued Email Retry:
        // Re-enable general notifications initially, create a notification + FAILED email delivery record,
        // then withdraw email consent before the retry scheduler runs.
        Notification queuedNotif = notificationRepository.save(Notification.builder()
                .userId(userBId)
                .userEmail("bob@tenant10.com")
                .type(NotificationType.GENERAL)
                .title("Queued Newsletter")
                .message("Optional update")
                .idempotencyKey("m15-retry-withdrawal-notif")
                .build());

        NotificationDeliveryRecord failedRecord = deliveryRecordRepository.save(NotificationDeliveryRecord.builder()
                .notificationId(queuedNotif.getId())
                .userId(userBId)
                .recipientEmail("bob@tenant10.com")
                .channel(NotificationChannel.EMAIL)
                .status(NotificationDeliveryRecord.DeliveryStatus.FAILED)
                .attemptCount(1)
                .failureReason("INITIAL_SMTP_TIMEOUT")
                .idempotencyKey("m15-retry-withdrawal-rec")
                .build());

        // User B withdraws email consent while the failed record is waiting for retry
        notificationService.updatePreferences(userBId, UpdateNotificationPreferenceRequest.builder()
                .enabled(true)
                .applicationNotificationsEnabled(true)
                .applicationStatusNotificationsEnabled(true)
                .interviewNotificationsEnabled(true)
                .interviewReminderNotificationsEnabled(true)
                .generalNotificationsEnabled(true)
                .inAppNotificationsEnabled(true)
                .emailNotificationsEnabled(false)
                .build());

        // Scheduler runs retry sweep -> must re-evaluate consent and mark record SUPPRESSED, NOT DELIVERED
        reminderScheduler.retryFailedDeliveries();

        NotificationDeliveryRecord afterRetry = deliveryRecordRepository.findById(failedRecord.getId()).orElseThrow();
        assertThat(afterRetry.getStatus()).isEqualTo(NotificationDeliveryRecord.DeliveryStatus.SUPPRESSED);
        assertThat(afterRetry.getFailureReason()).isEqualTo("EMAIL_CONSENT_WITHDRAWN_BEFORE_RETRY");
    }

    @Test
    @DisplayName("M15-09: Fail-closed behavior when preference/consent store is unavailable")
    void testConsentStoreUnavailableFailsClosedForOptionalAndAllowsEssential() {
        NotificationPreferenceRepository failingRepo = Mockito.mock(NotificationPreferenceRepository.class);
        Mockito.when(failingRepo.findByUserId(Mockito.anyLong()))
                .thenThrow(new RuntimeException("Simulated database/cache outage"));

        NotificationConsentPolicyEvaluator outageEvaluator = new NotificationConsentPolicyEvaluator(failingRepo);

        // Optional notification must fail closed (allowed = false)
        NotificationConsentPolicyEvaluator.ConsentDecision optionalDecision =
                outageEvaluator.evaluate(userAId, NotificationType.INTERVIEW_CREATED);
        assertThat(optionalDecision.isAllowed()).isFalse();
        assertThat(optionalDecision.getSuppressionReason()).isEqualTo("CONSENT_SOURCE_UNAVAILABLE_FAIL_CLOSED");

        // Essential security notification remains permitted under mandatory policy fallback
        NotificationConsentPolicyEvaluator.ConsentDecision essentialDecision =
                outageEvaluator.evaluate(userAId, NotificationType.VERIFICATION_ACTION_REQUIRED);
        assertThat(essentialDecision.isAllowed()).isTrue();
        assertThat(essentialDecision.getPolicySource()).isEqualTo("MANDATORY_SECURITY_POLICY_FALLBACK");
    }

    @Test
    @DisplayName("M15-07: Event consumer rejects unauthorized producers, unsupported schema versions, and cross-tenant payload mismatches")
    void testEventDrivenSecurityValidation() {
        // 1. Unauthorized producer identity -> rejected
        EventEnvelope<Map<String, Object>> rogueProducerEnvelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-rogue-" + UUID.randomUUID())
                .eventType("APPLICATION_STATUS_CHANGED")
                .eventVersion(1)
                .producer("untrusted-external-producer")
                .tenantId(10L)
                .payload(Map.of("userId", userAId, "email", "alice@tenant10.com"))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(rogueProducerEnvelope);
        assertThat(notificationRepository.count()).isZero();

        // 2. Unsupported event schema version (v99) -> rejected
        EventEnvelope<Map<String, Object>> unsupportedVersionEnvelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-v99-" + UUID.randomUUID())
                .eventType("APPLICATION_STATUS_CHANGED")
                .eventVersion(99)
                .producer("hyrrapp-application-service")
                .tenantId(10L)
                .payload(Map.of("userId", userAId, "email", "alice@tenant10.com"))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(unsupportedVersionEnvelope);
        assertThat(notificationRepository.count()).isZero();

        // 3. Conflicting tenantId in payload vs envelope header -> rejected
        EventEnvelope<Map<String, Object>> crossTenantPayloadEnvelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-xtenant-" + UUID.randomUUID())
                .eventType("APPLICATION_STATUS_CHANGED")
                .eventVersion(1)
                .producer("hyrrapp-application-service")
                .tenantId(10L)
                .payload(Map.of("userId", userAId, "tenantId", 999L, "email", "alice@tenant10.com"))
                .build();

        domainEventConsumer.handleCanonicalEventEnvelope(crossTenantPayloadEnvelope);
        assertThat(notificationRepository.count()).isZero();
    }

    @Test
    @DisplayName("M15-08: Privacy protection automatically redacts embedded JWTs/secrets from notification content and masks emails")
    void testPrivacyRedactionAndDataMinimization() {
        NotificationResponse created = notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(10L)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.GENERAL)
                .title("Debug header Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.abc123xyz")
                .message(" Diagnostic dump: password=MySuperSecretPassword123 and api_key=sk_live_99999 ")
                .idempotencyKey("m15-privacy-redaction")
                .build());

        assertThat(created).isNotNull();
        assertThat(created.getTitle()).contains("[REDACTED_TOKEN]").doesNotContain("eyJhbGci");
        assertThat(created.getMessage())
                .contains("password=[REDACTED_SECRET]")
                .contains("api_key=[REDACTED_SECRET]")
                .doesNotContain("MySuperSecretPassword123")
                .doesNotContain("sk_live_99999");

        assertThat(consentPolicyEvaluator.maskEmail("alice@tenant10.com")).isEqualTo("al***@tenant10.com");
    }
}

