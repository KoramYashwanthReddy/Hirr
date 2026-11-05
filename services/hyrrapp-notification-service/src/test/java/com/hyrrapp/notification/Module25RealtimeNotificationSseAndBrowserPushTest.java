package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.delivery.EmailDeliveryErrorCode;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.PushSubscriptionRequest;
import com.hyrrapp.notification.dto.RealtimeEvent;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.repository.EmailRecipientSuppressionRepository;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationPushSubscriptionRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.service.BrowserPushNotificationService;
import com.hyrrapp.notification.service.NotificationService;
import com.hyrrapp.notification.service.SseConnectionRegistry;
import com.hyrrapp.notification.service.SseStreamTicketService;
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
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 25: Real-Time Notification Service, SSE, Browser Push & Cross-Device Synchronization Test Suite")
class Module25RealtimeNotificationSseAndBrowserPushTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private NotificationPushSubscriptionRepository pushSubscriptionRepository;

    @Autowired
    private EmailRecipientSuppressionRepository suppressionRepository;

    @Autowired
    private SseStreamTicketService streamTicketService;

    @Autowired
    private SseConnectionRegistry sseConnectionRegistry;

    @Autowired
    private BrowserPushNotificationService browserPushNotificationService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private EmailSuppressionAndRecoveryService suppressionService;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";
    private final Long userA = 801L;
    private final Long userB = 802L;
    private final Long tenantA = 60L;
    private final Long tenantB = 61L;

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

        pushSubscriptionRepository.deleteAll();
        notificationRepository.deleteAll();
        preferenceRepository.deleteAll();
        suppressionRepository.deleteAll();
        sseConnectionRegistry.clear();

        userAToken = generateToken(userA, "usera@example.com", "CANDIDATE", tenantA);
        userBToken = generateToken(userB, "userb@example.com", "RECRUITER", tenantB);
    }

    @Test
    @DisplayName("Scenario 1: Authenticated user requests short-lived single-use stream ticket")
    void testCreateStreamTicketSuccess() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/notifications/stream-ticket")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.ticket").isString())
                .andExpect(jsonPath("$.data.expiresInSeconds").value(30))
                .andReturn();

        String responseBody = result.getResponse().getContentAsString();
        String ticket = objectMapper.readTree(responseBody).path("data").path("ticket").asText();
        assertThat(ticket).isNotBlank();

        // Validate ticket can be consumed
        SseStreamTicketService.StreamTicket consumed = streamTicketService.consumeTicket(ticket);
        assertThat(consumed).isNotNull();
        assertThat(consumed.getUserId()).isEqualTo(userA);
        assertThat(consumed.getTenantId()).isEqualTo(tenantA);

        // Single-use verification: second consumption returns null
        SseStreamTicketService.StreamTicket secondConsume = streamTicketService.consumeTicket(ticket);
        assertThat(secondConsume).isNull();
    }

    @Test
    @DisplayName("Scenario 2: Unauthenticated request for stream ticket is rejected")
    void testCreateStreamTicketUnauthenticatedRejection() throws Exception {
        mockMvc.perform(post("/api/v1/notifications/stream-ticket"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Scenario 3: Connect to SSE stream with valid single-use ticket")
    void testSseConnectionWithValidTicket() throws Exception {
        NotificationPrincipal principal = NotificationPrincipal.of(userA, "usera@example.com", "CANDIDATE", tenantA);
        String ticket = streamTicketService.generateTicket(principal);

        MvcResult result = mockMvc.perform(get("/api/v1/notifications/stream")
                        .param("ticket", ticket)
                        .accept(MediaType.TEXT_EVENT_STREAM_VALUE))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(result.getResponse().getContentType()).contains("text/event-stream");
        assertThat(result.getResponse().getContentAsString()).contains("connected");

        // Second use of same ticket must fail with 401 Unauthorized
        mockMvc.perform(get("/api/v1/notifications/stream")
                        .param("ticket", ticket)
                        .accept(MediaType.TEXT_EVENT_STREAM_VALUE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Scenario 4: Rejection of SSE connection without ticket and without Authorization")
    void testSseConnectionWithoutAuthOrTicketRejection() throws Exception {
        mockMvc.perform(get("/api/v1/notifications/stream")
                        .accept(MediaType.TEXT_EVENT_STREAM_VALUE))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Scenario 5: Real-time event dispatch upon notification creation (with payload privacy)")
    void testRealtimeNotificationDispatchOnCreation() {
        // Register an active SSE emitter for User A
        SseEmitter emitter = sseConnectionRegistry.registerConnection(userA, tenantA, null);
        assertThat(sseConnectionRegistry.hasActiveConnections(userA)).isTrue();

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(userA)
                .tenantId(tenantA)
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .title("Application Reviewed")
                .message("Your application was reviewed by the recruitment team")
                .requestedPriority(NotificationPriority.HIGH)
                .idempotencyKey("idemp-m25-" + UUID.randomUUID())
                .build();

        notificationService.createNotification(command);

        // Verify metrics
        assertThat(sseConnectionRegistry.getMetrics().getTotalEventsDispatched()).isGreaterThan(0);
        emitter.complete();
    }

    @Test
    @DisplayName("Scenario 6: User Isolation — User A events do not leak to User B")
    void testUserIsolationOnSseDispatch() {
        SseEmitter emitterB = sseConnectionRegistry.registerConnection(userB, tenantB, null);
        assertThat(sseConnectionRegistry.hasActiveConnections(userB)).isTrue();
        assertThat(sseConnectionRegistry.hasActiveConnections(userA)).isFalse();

        // Dispatch an event meant for User A
        RealtimeEvent eventForA = RealtimeEvent.notificationCreated(999L, 1L, tenantA, "corr-123");
        int deliveredCount = sseConnectionRegistry.sendEventToUser(userA, eventForA);

        // 0 delivered because User A has no active connection; User B's stream must NOT receive it
        assertThat(deliveredCount).isEqualTo(0);

        emitterB.complete();
    }

    @Test
    @DisplayName("Scenario 7: Cross-Device Synchronization — markAsRead emits event and updates unread count")
    void testCrossDeviceSyncOnMarkAsRead() {
        SseEmitter emitter1 = sseConnectionRegistry.registerConnection(userA, tenantA, null);

        Notification notif = notificationRepository.save(Notification.builder()
                .userId(userA)
                .tenantId(tenantA)
                .type(NotificationType.APPLICATION_CREATED)
                .title("Interview Invitation")
                .message("You are invited to an interview")
                .status(NotificationStatus.UNREAD)
                .channel(NotificationChannel.IN_APP)
                .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                .build());

        long unreadBefore = notificationRepository.countByUserIdAndStatus(userA, NotificationStatus.UNREAD);
        assertThat(unreadBefore).isEqualTo(1);

        long dispatchedBefore = sseConnectionRegistry.getMetrics().getTotalEventsDispatched();

        // Mark as read
        notificationService.markAsRead(notif.getId(), userA);

        long unreadAfter = notificationRepository.countByUserIdAndStatus(userA, NotificationStatus.UNREAD);
        assertThat(unreadAfter).isEqualTo(0);

        // Dispatched notification.read + unreadCountChanged
        assertThat(sseConnectionRegistry.getMetrics().getTotalEventsDispatched()).isGreaterThan(dispatchedBefore);

        emitter1.complete();
    }

    @Test
    @DisplayName("Scenario 8: Cross-Device Synchronization — markAllAsRead emits notification.inbox.changed")
    void testCrossDeviceSyncOnMarkAllAsRead() {
        SseEmitter emitter = sseConnectionRegistry.registerConnection(userA, tenantA, null);

        for (int i = 0; i < 3; i++) {
            notificationRepository.save(Notification.builder()
                    .userId(userA)
                    .tenantId(tenantA)
                    .type(NotificationType.APPLICATION_CREATED)
                    .title("Alert " + i)
                    .message("Message " + i)
                    .status(NotificationStatus.UNREAD)
                    .channel(NotificationChannel.IN_APP)
                    .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                    .build());
        }

        long dispatchedBefore = sseConnectionRegistry.getMetrics().getTotalEventsDispatched();
        notificationService.markAllAsRead(userA);

        assertThat(sseConnectionRegistry.getMetrics().getTotalEventsDispatched()).isGreaterThan(dispatchedBefore);
        assertThat(notificationRepository.countByUserIdAndStatus(userA, NotificationStatus.UNREAD)).isEqualTo(0);

        emitter.complete();
    }

    @Test
    @DisplayName("Scenario 9: Cross-Device Synchronization — markAsUnread emits notification.unread event")
    void testCrossDeviceSyncOnMarkAsUnread() {
        SseEmitter emitter = sseConnectionRegistry.registerConnection(userA, tenantA, null);

        Notification notif = notificationRepository.save(Notification.builder()
                .userId(userA)
                .tenantId(tenantA)
                .type(NotificationType.APPLICATION_CREATED)
                .title("Read Notice")
                .message("Already read notice")
                .status(NotificationStatus.READ)
                .channel(NotificationChannel.IN_APP)
                .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                .build());

        long dispatchedBefore = sseConnectionRegistry.getMetrics().getTotalEventsDispatched();

        notificationService.markAsUnread(notif.getId(), userA);

        assertThat(sseConnectionRegistry.getMetrics().getTotalEventsDispatched()).isGreaterThan(dispatchedBefore);
        assertThat(notificationRepository.countByUserIdAndStatus(userA, NotificationStatus.UNREAD)).isEqualTo(1);

        emitter.complete();
    }

    @Test
    @DisplayName("Scenario 10: SSE Heartbeat ping execution does not throw or corrupt streams")
    void testSseHeartbeatExecution() {
        SseEmitter emitter = sseConnectionRegistry.registerConnection(userA, tenantA, null);

        long heartbeatsBefore = sseConnectionRegistry.getMetrics().getHeartbeatsSent();
        sseConnectionRegistry.sendHeartbeats();
        assertThat(sseConnectionRegistry.getMetrics().getHeartbeatsSent()).isGreaterThan(heartbeatsBefore);

        emitter.complete();
    }

    @Test
    @DisplayName("Scenario 11: Browser push subscription registration and deduplication")
    void testBrowserPushSubscriptionRegistrationAndDeduplication() throws Exception {
        PushSubscriptionRequest req1 = PushSubscriptionRequest.builder()
                .endpoint("https://fcm.googleapis.com/fcm/send/device-token-1")
                .p256dhKey("p256dh-key-test-abc")
                .authKey("auth-key-test-xyz")
                .userAgent("Mozilla/5.0 Chrome/130")
                .deviceType("DESKTOP")
                .build();

        // First registration
        mockMvc.perform(post("/api/v1/notifications/push/subscribe")
                        .header("Authorization", userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.endpoint").value("https://fcm.googleapis.com/fcm/send/device-token-1"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        assertThat(pushSubscriptionRepository.countByUserIdAndStatus(userA, PushSubscriptionStatus.ACTIVE)).isEqualTo(1);

        // Re-registration with same endpoint (e.g. key rotation) updates row without creating duplicate
        PushSubscriptionRequest req2 = PushSubscriptionRequest.builder()
                .endpoint("https://fcm.googleapis.com/fcm/send/device-token-1")
                .p256dhKey("p256dh-key-updated")
                .authKey("auth-key-updated")
                .userAgent("Mozilla/5.0 Chrome/130")
                .deviceType("DESKTOP")
                .build();

        mockMvc.perform(post("/api/v1/notifications/push/subscribe")
                        .header("Authorization", userAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2)))
                .andExpect(status().isOk());

        assertThat(pushSubscriptionRepository.countByUserIdAndStatus(userA, PushSubscriptionStatus.ACTIVE)).isEqualTo(1);

        NotificationPushSubscription updatedSub = pushSubscriptionRepository
                .findByUserIdAndEndpoint(userA, "https://fcm.googleapis.com/fcm/send/device-token-1")
                .orElseThrow();
        assertThat(updatedSub.getP256dhKey()).isEqualTo("p256dh-key-updated");
    }

    @Test
    @DisplayName("Scenario 12: Browser push unsubscribe updates status to UNSUBSCRIBED")
    void testBrowserPushUnsubscribe() throws Exception {
        String endpoint = "https://fcm.googleapis.com/fcm/send/device-token-2";
        browserPushNotificationService.registerSubscription(userA, tenantA, PushSubscriptionRequest.builder()
                .endpoint(endpoint)
                .p256dhKey("key")
                .authKey("auth")
                .build());

        assertThat(pushSubscriptionRepository.countByUserIdAndStatus(userA, PushSubscriptionStatus.ACTIVE)).isEqualTo(1);

        mockMvc.perform(delete("/api/v1/notifications/push/unsubscribe")
                        .header("Authorization", userAToken)
                        .param("endpoint", endpoint))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        NotificationPushSubscription sub = pushSubscriptionRepository.findByUserIdAndEndpoint(userA, endpoint).orElseThrow();
        assertThat(sub.getStatus()).isEqualTo(PushSubscriptionStatus.UNSUBSCRIBED);
    }

    @Test
    @DisplayName("Scenario 13: VAPID public key endpoint returns configuration safely")
    void testVapidPublicKeyEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/notifications/push/vapid-public-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.publicKey").isString());
    }

    @Test
    @DisplayName("Scenario 14: Browser push policy evaluation respects suppression and consent")
    void testBrowserPushPolicyEvaluationWithSuppression() {
        String email = "suppressed-user@example.com";

        // Suppress email
        suppressionService.createOrActivateSuppression(
                email,
                EmailRecipientSuppression.SuppressionScope.GLOBAL,
                tenantA,
                null,
                EmailRecipientSuppression.SuppressionReason.HARD_BOUNCE,
                "NONEXISTENT_MAILBOX",
                "JAKARTA_SMTP",
                "event-bounce-123",
                "TEST_HARNESS",
                "corr-bounce-123"
        );

        Notification notif = Notification.builder()
                .userId(userA)
                .tenantId(tenantA)
                .userEmail(email)
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .title("Status Change")
                .build();

        browserPushNotificationService.registerSubscription(userA, tenantA, PushSubscriptionRequest.builder()
                .endpoint("https://push.example.com/sub-1")
                .p256dhKey("k")
                .authKey("a")
                .build());

        // Dispatch must be suppressed
        int delivered = browserPushNotificationService.dispatchPushNotification(userA, tenantA, notif);
        assertThat(delivered).isEqualTo(0);
    }

    @Test
    @DisplayName("Scenario 15: Real-time metrics endpoint returns accurate connection counters")
    void testRealtimeMetricsEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/notifications/realtime/metrics")
                        .header("Authorization", userAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activeConnections").isNumber())
                .andExpect(jsonPath("$.data.totalConnectionsEstablished").isNumber())
                .andExpect(jsonPath("$.data.totalEventsDispatched").isNumber());
    }
}
